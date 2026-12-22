import { OAuth2Client } from 'google-auth-library';
import { prisma } from '../../config/database.js';
import { env } from '../../config/env.js';
import { logger } from '../../config/logger.js';
import { Errors } from '../../utils/appError.js';
import { openSecret, sealSecret } from '../../utils/secretBox.js';
import { isValidTimeZone } from '../../utils/timezone.js';
import { CalendarApi, GoogleApiError } from './calendarApi.js';
import { fromGoogleEvent, toGoogleEvent, type GoogleEvent } from './mapping.js';
import { planSync } from './plan.js';

export const CALENDAR_SCOPE = 'https://www.googleapis.com/auth/calendar.events';
const DAY_MS = 24 * 60 * 60 * 1000;
/** Sync covers a month back and six months ahead. */
const WINDOW_BACK_DAYS = 30;
const WINDOW_AHEAD_DAYS = 180;
/** A sync requested within this time of the last one is skipped. */
const MIN_SYNC_INTERVAL_MS = 20_000;
export const RECONNECT_REQUIRED = 'reconnect_required';

export function isGoogleCalendarAvailable(): boolean {
  return Boolean(env.GOOGLE_CLIENT_ID && env.GOOGLE_CLIENT_SECRET && env.TOKEN_ENCRYPTION_KEY.length >= 32);
}

export interface GoogleCalendarStatus {
  available: boolean;
  connected: boolean;
  googleEmail: string | null;
  lastSyncedAt: string | null;
  needsReconnect: boolean;
}

export async function getStatus(userId: string): Promise<GoogleCalendarStatus> {
  const link = await prisma.googleCalendarLink.findUnique({ where: { userId } });
  return {
    available: isGoogleCalendarAvailable(),
    connected: Boolean(link),
    googleEmail: link?.googleEmail ?? null,
    lastSyncedAt: link?.lastSyncedAt?.toISOString() ?? null,
    needsReconnect: link?.lastError === RECONNECT_REQUIRED,
  };
}

/** Exchanges the app's one-time server auth code for a refresh token and links the calendar. */
export async function connect(userId: string, serverAuthCode: string): Promise<GoogleCalendarStatus> {
  if (!isGoogleCalendarAvailable()) {
    throw Errors.badRequest('Google Calendar sync is not configured on this server');
  }

  const tokenResponse = await fetch('https://oauth2.googleapis.com/token', {
    method: 'POST',
    headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
    body: new URLSearchParams({
      code: serverAuthCode,
      client_id: env.GOOGLE_CLIENT_ID,
      client_secret: env.GOOGLE_CLIENT_SECRET,
      redirect_uri: '', // codes from Android apps have no redirect URI
      grant_type: 'authorization_code',
    }),
    signal: AbortSignal.timeout(20_000),
  });
  const tokens = (await tokenResponse.json().catch(() => ({}))) as {
    access_token?: string;
    refresh_token?: string;
    scope?: string;
    error?: string;
  };
  if (!tokenResponse.ok || !tokens.access_token) {
    logger.warn({ status: tokenResponse.status, error: tokens.error }, 'Google code exchange failed');
    throw Errors.badRequest('Google did not accept the sign-in. Please try connecting again.');
  }
  if (!tokens.scope?.split(' ').includes(CALENDAR_SCOPE)) {
    throw Errors.badRequest('Calendar access was not granted. Please allow access to your calendar.');
  }
  if (!tokens.refresh_token) {
    throw Errors.badRequest('Google did not return offline access. Please try connecting again.');
  }

  // The primary calendar's id is the account's email address.
  const api = new CalendarApi(async () => tokens.access_token!);
  const calendar = await api.getPrimaryCalendar().catch(() => null);

  await prisma.googleCalendarLink.upsert({
    where: { userId },
    create: {
      userId,
      googleEmail: calendar?.id ?? null,
      encryptedRefreshToken: sealSecret(tokens.refresh_token, env.TOKEN_ENCRYPTION_KEY),
    },
    update: {
      googleEmail: calendar?.id ?? null,
      encryptedRefreshToken: sealSecret(tokens.refresh_token, env.TOKEN_ENCRYPTION_KEY),
      lastError: null,
      lastSyncedAt: null,
    },
  });

  await syncUser(userId, { force: true }).catch((error) =>
    logger.warn({ err: error, userId }, 'First Google Calendar sync failed')
  );
  return getStatus(userId);
}

/**
 * Unlinks Google. Events imported from Google are removed (they live on in Google);
 * DailyMind's own events stay, and are matched up again if the user reconnects.
 */
export async function disconnect(userId: string): Promise<void> {
  const link = await prisma.googleCalendarLink.findUnique({ where: { userId } });
  if (!link) return;

  // Google Calendar and Gmail share one Google grant: revoking a token ends both. Only revoke
  // when Gmail isn't linked; otherwise forgetting the token is enough.
  const gmailLinked = (await prisma.gmailLink.count({ where: { userId } })) > 0;
  if (!gmailLinked) {
    try {
      const refreshToken = openSecret(link.encryptedRefreshToken, env.TOKEN_ENCRYPTION_KEY);
      await fetch(`https://oauth2.googleapis.com/revoke?token=${encodeURIComponent(refreshToken)}`, {
        method: 'POST',
        signal: AbortSignal.timeout(10_000),
      });
    } catch (error) {
      logger.warn({ err: error, userId }, 'Google token revoke failed; unlinking anyway');
    }
  }

  const now = new Date();
  const imported = await prisma.event.findMany({
    where: { userId, fromGoogle: true, deletedAt: null },
    select: { id: true },
  });
  const importedIds = imported.map((e) => e.id);

  await prisma.$transaction([
    prisma.event.updateMany({
      where: { id: { in: importedIds } },
      data: { deletedAt: now, googleEventId: null, syncVersion: { increment: 1 } },
    }),
    prisma.reminder.updateMany({
      where: { userId, eventId: { in: importedIds }, deletedAt: null },
      data: { deletedAt: now, syncVersion: { increment: 1 } },
    }),
    prisma.event.updateMany({
      where: { userId, googleEventId: { not: null } },
      data: { googleEventId: null, googleUpdated: null, googleSyncedAt: null },
    }),
    prisma.googleCalendarLink.delete({ where: { userId } }),
  ]);
}

// ---- Sync scheduling: one sync per user at a time; edits ask for a sync a moment later. ----

const running = new Map<string, Promise<void>>();
const pending = new Map<string, NodeJS.Timeout>();

/** Fire-and-forget sync shortly after an edit (several quick edits share one sync). */
export function requestSync(userId: string, delayMs = 1500): void {
  if (!isGoogleCalendarAvailable()) return;
  clearTimeout(pending.get(userId));
  pending.set(
    userId,
    setTimeout(() => {
      pending.delete(userId);
      syncUser(userId, { force: true }).catch((error) =>
        logger.warn({ err: error, userId }, 'Background Google Calendar sync failed')
      );
    }, delayMs).unref()
  );
}

export async function syncUser(userId: string, options: { force?: boolean } = {}): Promise<void> {
  const inFlight = running.get(userId);
  if (inFlight) return inFlight;
  const job = runSync(userId, options.force ?? false).finally(() => running.delete(userId));
  running.set(userId, job);
  return job;
}

async function runSync(userId: string, force: boolean): Promise<void> {
  if (!isGoogleCalendarAvailable()) return;
  const link = await prisma.googleCalendarLink.findUnique({ where: { userId } });
  if (!link || link.lastError === RECONNECT_REQUIRED) return;
  if (!force && link.lastSyncedAt && Date.now() - link.lastSyncedAt.getTime() < MIN_SYNC_INTERVAL_MS) return;

  const oauth = new OAuth2Client(env.GOOGLE_CLIENT_ID, env.GOOGLE_CLIENT_SECRET);
  oauth.setCredentials({ refresh_token: openSecret(link.encryptedRefreshToken, env.TOKEN_ENCRYPTION_KEY) });
  const api = new CalendarApi(async () => {
    const { token } = await oauth.getAccessToken();
    if (!token) throw new Error('No Google access token');
    return token;
  }, link.calendarId);

  const now = Date.now();
  const window = { from: new Date(now - WINDOW_BACK_DAYS * DAY_MS), to: new Date(now + WINDOW_AHEAD_DAYS * DAY_MS) };

  let googleEvents: GoogleEvent[];
  try {
    googleEvents = await api.listEvents(window.from, window.to);
  } catch (error) {
    const lostAccess =
      (error instanceof GoogleApiError && (error.status === 401 || error.status === 403)) ||
      /invalid_grant/i.test(String((error as Error)?.message ?? error));
    await prisma.googleCalendarLink.update({
      where: { userId },
      data: { lastError: lostAccess ? RECONNECT_REQUIRED : String((error as Error).message).slice(0, 300) },
    });
    if (lostAccess) {
      logger.warn({ userId }, 'Google Calendar access lost; user must reconnect');
      return;
    }
    throw error;
  }

  const locals = await prisma.event.findMany({
    where: {
      userId,
      OR: [{ googleEventId: { not: null } }, { deletedAt: null, fromGoogle: false, endsAt: { gte: window.from } }],
    },
  });
  const localsById = new Map(locals.map((e) => [e.id, e]));
  const profileTz = (await prisma.userProfile.findUnique({ where: { userId }, select: { timezone: true } }))?.timezone;
  const tz = profileTz && isValidTimeZone(profileTz) ? profileTz : env.DEFAULT_TIMEZONE;

  const plan = planSync(locals, googleEvents, window);
  let failures = 0;
  const attempt = async (what: string, action: () => Promise<unknown>) => {
    try {
      await action();
    } catch (error) {
      failures += 1;
      logger.warn({ err: error, userId, what }, 'Google Calendar sync step failed');
    }
  };

  /** Marks `localId` as in step with Google, unless it was edited while we worked. */
  const markSynced = async (localId: string, google: GoogleEvent, extra: Record<string, unknown> = {}) => {
    const seenUpdatedAt = localsById.get(localId)?.updatedAt;
    const stamp = new Date();
    await prisma.event.updateMany({
      where: { id: localId, ...(seenUpdatedAt ? { updatedAt: seenUpdatedAt } : {}) },
      data: {
        ...extra,
        googleEventId: google.id,
        googleUpdated: google.updated ? new Date(google.updated) : stamp,
        googleSyncedAt: stamp,
        updatedAt: stamp,
      },
    });
  };

  const softDelete = async (localId: string) => {
    const stamp = new Date();
    await prisma.$transaction([
      prisma.event.update({
        where: { id: localId },
        data: { deletedAt: stamp, googleEventId: null, syncVersion: { increment: 1 } },
      }),
      prisma.reminder.updateMany({
        where: { eventId: localId, deletedAt: null },
        data: { deletedAt: stamp, syncVersion: { increment: 1 } },
      }),
    ]);
  };

  for (const google of plan.pullCreate) {
    const fields = fromGoogleEvent(google, tz);
    if (!fields) continue;
    await attempt('import', async () => {
      const stamp = new Date();
      await prisma.event.create({
        data: {
          userId,
          ...fields,
          fromGoogle: true,
          googleEventId: google.id,
          googleUpdated: google.updated ? new Date(google.updated) : stamp,
          googleSyncedAt: stamp,
          updatedAt: stamp,
        },
      });
    });
  }

  for (const { localId, google } of plan.pullUpdate) {
    const fields = fromGoogleEvent(google, tz);
    if (!fields) continue;
    await attempt('update from Google', () => markSynced(localId, google, { ...fields, syncVersion: { increment: 1 } }));
  }

  for (const localId of plan.pullDelete) {
    await attempt('delete from Google', () => softDelete(localId));
  }

  for (const { localId, google } of plan.link) {
    // Linked without marking synced, so our version is pushed next.
    await attempt('link', () =>
      prisma.event.update({
        where: { id: localId },
        data: { googleEventId: google.id, googleUpdated: google.updated ? new Date(google.updated) : null },
      })
    );
  }

  for (const localId of plan.pushInsert) {
    const local = localsById.get(localId);
    if (!local) continue;
    await attempt('create in Google', async () => {
      const created = await api.insertEvent(toGoogleEvent(local));
      await markSynced(localId, created);
    });
  }

  for (const localId of plan.pushPatch) {
    const local = localsById.get(localId);
    if (!local?.googleEventId) continue;
    await attempt('update in Google', async () => {
      try {
        const updated = await api.patchEvent(local.googleEventId!, toGoogleEvent(local));
        await markSynced(localId, updated);
      } catch (error) {
        if (error instanceof GoogleApiError && error.isGone) {
          await softDelete(localId); // deleted in Google: the delete wins
          return;
        }
        throw error;
      }
    });
  }

  for (const { localId, googleEventId } of plan.pushDelete) {
    await attempt('delete in Google', async () => {
      await api.deleteEvent(googleEventId);
      await prisma.event.update({ where: { id: localId }, data: { googleEventId: null } });
    });
  }

  await prisma.googleCalendarLink.update({
    where: { userId },
    data: { lastSyncedAt: new Date(), lastError: failures ? `${failures} change(s) did not sync` : null },
  });

  logger.info(
    {
      userId,
      imported: plan.pullCreate.length,
      updatedFromGoogle: plan.pullUpdate.length,
      deletedFromGoogle: plan.pullDelete.length,
      pushedNew: plan.pushInsert.length,
      pushedChanges: plan.pushPatch.length,
      pushedDeletes: plan.pushDelete.length,
      failures,
    },
    'Google Calendar sync done'
  );
}
