import { OAuth2Client } from 'google-auth-library';
import { prisma } from '../../config/database.js';
import { env } from '../../config/env.js';
import { logger } from '../../config/logger.js';
import { toExtractionRow } from '../../modules/inbox/inbox.routes.js';
import { Errors } from '../../utils/appError.js';
import { openSecret, sealSecret } from '../../utils/secretBox.js';
import { isValidTimeZone } from '../../utils/timezone.js';
import { AiExtractionError, AiUnavailableError, isAiEnabled, type ExtractedItem } from '../aiExtractor.js';
import { readEmail } from './emailReader.js';
import { GmailApi, GmailApiError } from './gmailApi.js';
import { gmailLink, header, messageText, senderName, shouldScan } from './message.js';

export const GMAIL_SCOPE = 'https://www.googleapis.com/auth/gmail.readonly';
export const RECONNECT_REQUIRED = 'reconnect_required';

/**
 * What a scan looks at: the last 3 days of the inbox, without promotions, social and forum mail.
 * Updates stay in: bills, bookings and college or office notices often land there.
 */
export const SCAN_QUERY = 'in:inbox newer_than:3d -category:promotions -category:social -category:forums';
/** How many message ids to list per scan, and how many new emails the AI reads per scan at most. */
const LIST_LIMIT = 40;
const MAX_NEW_PER_SCAN = 8;
/** Stop starting new emails after this long, so a scan fits in one app request; the rest wait for the next scan. */
const SCAN_TIME_BUDGET_MS = 55_000;
/** AI calls cost money: an automatic scan runs at most this often. "Scan now" skips the wait. */
const MIN_SCAN_INTERVAL_MS = 10 * 60 * 1000;
/** Seen-message ids older than this are dropped; the scan only looks 3 days back anyway. */
const SEEN_RETENTION_MS = 14 * 24 * 60 * 60 * 1000;

export function isGmailAvailable(): boolean {
  return Boolean(env.GOOGLE_CLIENT_ID && env.GOOGLE_CLIENT_SECRET && env.TOKEN_ENCRYPTION_KEY.length >= 32);
}

export interface GmailStatus {
  available: boolean;
  connected: boolean;
  googleEmail: string | null;
  lastSyncedAt: string | null;
  needsReconnect: boolean;
  /** True while the AI is off on this server: Gmail can't be scanned. */
  aiUnavailable: boolean;
  scanning: boolean;
  /** Important emails shown in Inbox (until the user dismisses them). */
  pendingCount: number;
}

export async function getStatus(userId: string): Promise<GmailStatus> {
  const link = await prisma.gmailLink.findUnique({ where: { userId } });
  const pendingCount = link
    ? await prisma.inboxItem.count({ where: { userId, sourceType: 'GMAIL' } })
    : 0;
  return {
    available: isGmailAvailable(),
    connected: Boolean(link),
    googleEmail: link?.googleEmail ?? null,
    lastSyncedAt: link?.lastSyncedAt?.toISOString() ?? null,
    needsReconnect: link?.lastError === RECONNECT_REQUIRED,
    aiUnavailable: !isAiEnabled(),
    scanning: running.has(userId),
    pendingCount,
  };
}

/** Exchanges the app's one-time server auth code for a refresh token and links Gmail. */
export async function connect(userId: string, serverAuthCode: string): Promise<GmailStatus> {
  if (!isGmailAvailable()) throw Errors.badRequest('Gmail is not configured on this server');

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
    logger.warn({ status: tokenResponse.status, error: tokens.error }, 'Gmail code exchange failed');
    throw Errors.badRequest('Google did not accept the sign-in. Please try connecting again.');
  }
  if (!tokens.scope?.split(' ').includes(GMAIL_SCOPE)) {
    throw Errors.badRequest('Gmail access was not granted. Please allow DailyMind to read your email.');
  }
  if (!tokens.refresh_token) {
    throw Errors.badRequest('Google did not return offline access. Please try connecting again.');
  }

  const profile = await new GmailApi(async () => tokens.access_token!).getProfile().catch(() => null);
  const sealed = sealSecret(tokens.refresh_token, env.TOKEN_ENCRYPTION_KEY);
  await prisma.gmailLink.upsert({
    where: { userId },
    create: { userId, googleEmail: profile?.emailAddress ?? null, encryptedRefreshToken: sealed },
    update: {
      googleEmail: profile?.emailAddress ?? null,
      encryptedRefreshToken: sealed,
      lastError: null,
      lastSyncedAt: null,
    },
  });

  // The first scan reads up to a few emails with AI; run it in the background so connecting stays quick.
  startScan(userId, { force: true });
  return getStatus(userId);
}

/**
 * Unlinks Gmail and deletes everything DailyMind kept from it: the scanned-message list and the
 * Inbox entries made from emails. Tasks and events the user already approved stay.
 */
export async function disconnect(userId: string): Promise<void> {
  const link = await prisma.gmailLink.findUnique({ where: { userId } });
  if (!link) return;

  // Gmail and Google Calendar share one Google grant: revoking a token ends both. Only revoke
  // when Calendar isn't linked; otherwise forgetting the token is enough.
  const calendarLinked = (await prisma.googleCalendarLink.count({ where: { userId } })) > 0;
  if (!calendarLinked) {
    try {
      const refreshToken = openSecret(link.encryptedRefreshToken, env.TOKEN_ENCRYPTION_KEY);
      await fetch(`https://oauth2.googleapis.com/revoke?token=${encodeURIComponent(refreshToken)}`, {
        method: 'POST',
        signal: AbortSignal.timeout(10_000),
      });
    } catch (error) {
      logger.warn({ err: error, userId }, 'Gmail token revoke failed; unlinking anyway');
    }
  }

  await prisma.$transaction([
    prisma.inboxItem.deleteMany({ where: { userId, sourceType: 'GMAIL' } }),
    prisma.gmailSeenMessage.deleteMany({ where: { userId } }),
    prisma.gmailLink.delete({ where: { userId } }),
  ]);
}

// ---- Scanning: one scan per user at a time. ----

const running = new Map<string, Promise<ScanResult>>();

export interface ScanResult {
  scanned: number;
  important: number;
}

/** Starts a scan without waiting for it. */
export function startScan(userId: string, options: { force?: boolean } = {}): void {
  scanUser(userId, options).catch((error) => logger.warn({ err: error, userId }, 'Gmail scan failed'));
}

export async function scanUser(userId: string, options: { force?: boolean } = {}): Promise<ScanResult> {
  const inFlight = running.get(userId);
  if (inFlight) return inFlight;
  const job = runScan(userId, options.force ?? false).finally(() => running.delete(userId));
  running.set(userId, job);
  return job;
}

async function runScan(userId: string, force: boolean): Promise<ScanResult> {
  const none = { scanned: 0, important: 0 };
  if (!isGmailAvailable() || !isAiEnabled()) return none;
  const link = await prisma.gmailLink.findUnique({ where: { userId } });
  if (!link || link.lastError === RECONNECT_REQUIRED) return none;
  if (!force && link.lastSyncedAt && Date.now() - link.lastSyncedAt.getTime() < MIN_SCAN_INTERVAL_MS) return none;

  const oauth = new OAuth2Client(env.GOOGLE_CLIENT_ID, env.GOOGLE_CLIENT_SECRET);
  oauth.setCredentials({ refresh_token: openSecret(link.encryptedRefreshToken, env.TOKEN_ENCRYPTION_KEY) });
  const api = new GmailApi(async () => {
    const { token } = await oauth.getAccessToken();
    if (!token) throw new Error('No Google access token');
    return token;
  });

  const startedAt = Date.now();
  let ids: string[];
  try {
    ids = await api.listMessageIds(SCAN_QUERY, LIST_LIMIT);
  } catch (error) {
    await recordFailure(userId, error);
    return none;
  }

  const seen = await prisma.gmailSeenMessage.findMany({
    where: { userId, messageId: { in: ids } },
    select: { messageId: true },
  });
  const seenIds = new Set(seen.map((s) => s.messageId));
  // Oldest first, so a scan cut short leaves the newest mail for next time in order.
  const fresh = ids.filter((id) => !seenIds.has(id)).slice(0, MAX_NEW_PER_SCAN).reverse();
  const timezone = await userTimezone(userId);

  const result: ScanResult = { scanned: 0, important: 0 };
  for (const messageId of fresh) {
    if (Date.now() - startedAt > SCAN_TIME_BUDGET_MS) break;
    try {
      const message = await api.getMessage(messageId);
      let inboxItemId: string | null = null;
      if (shouldScan(message)) {
        const { subject, text } = messageText(message);
        const reading = await readEmail(text, timezone);
        // Only important email becomes a card in Inbox; the rest leave nothing but the seen id.
        if (reading.important) {
          inboxItemId = await saveEmail(userId, {
            subject,
            text,
            sender: senderName(header(message, 'From')),
            summary: reading.summary,
            url: gmailLink(messageId, link.googleEmail),
            items: reading.items,
            timezone,
          });
          result.important += 1;
        }
      }
      await prisma.gmailSeenMessage.upsert({
        where: { userId_messageId: { userId, messageId } },
        create: { userId, messageId, inboxItemId },
        update: {},
      });
      result.scanned += 1;
    } catch (error) {
      if (error instanceof AiUnavailableError || error instanceof AiExtractionError) {
        // AI busy or off: leave this email unseen and try again on the next scan.
        logger.warn({ userId, reason: error.message }, 'Gmail scan paused: AI unavailable');
        break;
      }
      if (error instanceof GmailApiError && error.status === 404) {
        // Deleted between listing and reading.
        await prisma.gmailSeenMessage
          .create({ data: { userId, messageId } })
          .catch(() => undefined);
        continue;
      }
      await recordFailure(userId, error);
      return result;
    }
  }

  await prisma.$transaction([
    prisma.gmailLink.update({ where: { userId }, data: { lastSyncedAt: new Date(), lastError: null } }),
    prisma.gmailSeenMessage.deleteMany({
      where: { userId, seenAt: { lt: new Date(Date.now() - SEEN_RETENTION_MS) } },
    }),
  ]);
  if (result.scanned > 0) logger.info({ userId, ...result }, 'Gmail scanned');
  return result;
}

async function saveEmail(
  userId: string,
  email: {
    subject: string;
    text: string;
    sender: string | null;
    summary: string;
    url: string;
    items: ExtractedItem[];
    timezone: string;
  },
): Promise<string> {
  const item = await prisma.inboxItem.create({
    data: {
      userId,
      sourceType: 'GMAIL',
      sourceLabel: email.subject.slice(0, 160),
      sender: email.sender?.slice(0, 120) ?? null,
      summary: email.summary || null,
      externalUrl: email.url,
      rawContent: email.text,
      processingStatus: 'COMPLETED',
      processedAt: new Date(),
    },
  });
  if (email.items.length > 0) {
    const rows = await Promise.all(email.items.map((extracted) => toExtractionRow(extracted, userId, item.id, email.timezone)));
    await prisma.aIExtraction.createMany({ data: rows });
  }
  return item.id;
}

async function recordFailure(userId: string, error: unknown): Promise<void> {
  const lostAccess =
    (error instanceof GmailApiError &&
      (error.status === 401 || (error.status === 403 && !/rate|quota/i.test(error.message)))) ||
    /invalid_grant/i.test(String((error as Error)?.message ?? error));
  await prisma.gmailLink
    .update({
      where: { userId },
      data: { lastError: lostAccess ? RECONNECT_REQUIRED : String((error as Error)?.message ?? error).slice(0, 300) },
    })
    .catch(() => undefined);
  if (lostAccess) logger.warn({ userId }, 'Gmail access lost; user must reconnect');
  else logger.warn({ err: error, userId }, 'Gmail scan failed');
}

async function userTimezone(userId: string): Promise<string> {
  const tz = (await prisma.userProfile.findUnique({ where: { userId }, select: { timezone: true } }))?.timezone;
  return tz && isValidTimeZone(tz) ? tz : env.DEFAULT_TIMEZONE;
}
