import crypto from 'node:crypto';
import { prisma } from '../../config/database.js';
import { env } from '../../config/env.js';
import { logger } from '../../config/logger.js';
import { ReminderTargetType } from '../../generated/prisma/enums.js';
import { Errors } from '../../utils/appError.js';
import { recordAuditLog } from '../auditService.js';
import { openSecret, sealSecret } from '../../utils/secretBox.js';
import { isValidTimeZone } from '../../utils/timezone.js';
import {
  defaultReminderAt,
  planImport,
  summarizeDatabase,
  taskFromPage,
  type DatabaseSummary,
  type NotionPage,
  ownerEmailOf,
  type TokenOwner,
} from './mapping.js';
import { NotionApi, NotionApiError, NOTION_VERSION } from './notionApi.js';

/*
 * Notion import: read-only. The user connects a workspace, picks one database, and its pages that
 * have a due date become DailyMind tasks. Edits made in Notion flow in on each sync; DailyMind never
 * writes to Notion. A task edited in DailyMind keeps those edits until the Notion page changes again.
 */

const MIN_SYNC_INTERVAL_MS = 20_000;
const STATE_TTL_MS = 10 * 60 * 1000;
export const RECONNECT_REQUIRED = 'reconnect_required';
export const DATABASE_MISSING = 'database_missing';
/** The app opens this link after Notion sends the user back to us. */
export const APP_RETURN_URL = 'dailymind://integrations/notion';

export function isNotionAvailable(): boolean {
  return Boolean(
    env.NOTION_CLIENT_ID && env.NOTION_CLIENT_SECRET && env.NOTION_REDIRECT_URI && env.TOKEN_ENCRYPTION_KEY.length >= 32
  );
}

export interface NotionStatus {
  available: boolean;
  connected: boolean;
  workspaceName: string | null;
  /** The Notion account's email, or null when Notion didn't share it. */
  ownerEmail: string | null;
  databaseId: string | null;
  databaseTitle: string | null;
  lastSyncedAt: string | null;
  needsReconnect: boolean;
  /** The chosen database is no longer shared with DailyMind. */
  databaseMissing: boolean;
  importedCount: number;
}

export async function getStatus(userId: string): Promise<NotionStatus> {
  const link = await prisma.notionLink.findUnique({ where: { userId } });
  const importedCount = link
    ? await prisma.task.count({ where: { userId, notionPageId: { not: null }, deletedAt: null } })
    : 0;
  return {
    available: isNotionAvailable(),
    connected: Boolean(link),
    workspaceName: link?.workspaceName ?? null,
    ownerEmail: link?.ownerEmail ?? null,
    databaseId: link?.databaseId ?? null,
    databaseTitle: link?.databaseTitle ?? null,
    lastSyncedAt: link?.lastSyncedAt?.toISOString() ?? null,
    needsReconnect: link?.lastError === RECONNECT_REQUIRED,
    databaseMissing: link?.lastError === DATABASE_MISSING,
    importedCount,
  };
}

// ---- Connecting ----

/** Notion's consent page. `state` is sealed so only this user's callback can finish the link. */
export function authorizeUrl(userId: string): string {
  if (!isNotionAvailable()) throw Errors.badRequest('Notion is not configured on this server');
  const state = sealSecret(
    JSON.stringify({ u: userId, e: Date.now() + STATE_TTL_MS, n: crypto.randomBytes(8).toString('hex') }),
    env.TOKEN_ENCRYPTION_KEY
  );
  const params = new URLSearchParams({
    client_id: env.NOTION_CLIENT_ID,
    response_type: 'code',
    owner: 'user',
    redirect_uri: env.NOTION_REDIRECT_URI,
    state,
  });
  return `https://api.notion.com/v1/oauth/authorize?${params}`;
}

function userFromState(state: string): string | null {
  try {
    const parsed = JSON.parse(openSecret(state, env.TOKEN_ENCRYPTION_KEY)) as { u?: string; e?: number };
    if (!parsed.u || !parsed.e || parsed.e < Date.now()) return null;
    return parsed.u;
  } catch {
    return null;
  }
}

interface TokenResponse {
  access_token?: string;
  refresh_token?: string;
  workspace_name?: string | null;
  owner?: TokenOwner | null;
  error?: string;
}

async function tokenRequest(body: Record<string, string>): Promise<TokenResponse & { ok: boolean; status: number }> {
  const basic = Buffer.from(`${env.NOTION_CLIENT_ID}:${env.NOTION_CLIENT_SECRET}`).toString('base64');
  const res = await fetch('https://api.notion.com/v1/oauth/token', {
    method: 'POST',
    headers: {
      Authorization: `Basic ${basic}`,
      'Content-Type': 'application/json',
      'Notion-Version': NOTION_VERSION,
    },
    body: JSON.stringify(body),
    signal: AbortSignal.timeout(20_000),
  });
  const json = (await res.json().catch(() => ({}))) as TokenResponse;
  return { ...json, ok: res.ok, status: res.status };
}

/**
 * Finishes the browser sign-in: checks `state`, swaps `code` for a token and stores it.
 * Returns the app link to send the browser to, with the outcome in its query.
 */
export async function handleCallback(query: { code?: string; state?: string; error?: string }): Promise<string> {
  const back = (result: 'connected' | 'cancelled' | 'error') => `${APP_RETURN_URL}?result=${result}`;
  if (!isNotionAvailable()) return back('error');
  if (query.error) return back('cancelled'); // e.g. access_denied: the user pressed Cancel
  const userId = query.state ? userFromState(query.state) : null;
  if (!userId || !query.code) return back('error');

  const tokens = await tokenRequest({
    grant_type: 'authorization_code',
    code: query.code,
    redirect_uri: env.NOTION_REDIRECT_URI,
  }).catch((error) => {
    logger.warn({ err: error }, 'Notion token request failed');
    return null;
  });
  if (!tokens?.ok || !tokens.access_token) {
    logger.warn({ status: tokens?.status, error: tokens?.error }, 'Notion code exchange failed');
    return back('error');
  }

  const sealedRefresh = tokens.refresh_token ? sealSecret(tokens.refresh_token, env.TOKEN_ENCRYPTION_KEY) : null;
  await prisma.notionLink.upsert({
    where: { userId },
    create: {
      userId,
      workspaceName: tokens.workspace_name ?? null,
      ownerEmail: ownerEmailOf(tokens),
      encryptedAccessToken: sealSecret(tokens.access_token, env.TOKEN_ENCRYPTION_KEY),
      encryptedRefreshToken: sealedRefresh,
    },
    update: {
      workspaceName: tokens.workspace_name ?? null,
      ownerEmail: ownerEmailOf(tokens),
      encryptedAccessToken: sealSecret(tokens.access_token, env.TOKEN_ENCRYPTION_KEY),
      encryptedRefreshToken: sealedRefresh,
      lastError: null,
    },
  });

  await recordAuditLog({ userId, action: 'integration.notion.connect', resource: 'NotionLink' });

  // If exactly one usable database was shared, pick it so the user has nothing more to do.
  try {
    const link = await prisma.notionLink.findUnique({ where: { userId } });
    if (link && !link.databaseId) {
      const usable = (await listDatabases(userId)).filter((db) => db.dateProperty);
      const only = usable.length === 1 ? usable[0] : undefined;
      if (only) await selectDatabase(userId, only.id);
    } else if (link?.databaseId) {
      await syncUser(userId, { force: true });
    }
  } catch (error) {
    logger.warn({ err: error, userId }, 'Notion setup after connect did not finish');
  }
  return back('connected');
}

// ---- Tokens ----

async function withApi<T>(userId: string, work: (api: NotionApi) => Promise<T>): Promise<T> {
  const link = await prisma.notionLink.findUnique({ where: { userId } });
  if (!link) throw Errors.notFound('Notion connection');
  const token = openSecret(link.encryptedAccessToken, env.TOKEN_ENCRYPTION_KEY);
  try {
    return await work(new NotionApi(token));
  } catch (error) {
    if (!(error instanceof NotionApiError && error.isUnauthorized)) throw error;
    // Try a refresh when Notion gave us a refresh token; otherwise the user must reconnect.
    const refreshed = link.encryptedRefreshToken
      ? await tokenRequest({
          grant_type: 'refresh_token',
          refresh_token: openSecret(link.encryptedRefreshToken, env.TOKEN_ENCRYPTION_KEY),
        }).catch(() => null)
      : null;
    if (!refreshed?.ok || !refreshed.access_token) {
      await prisma.notionLink.update({ where: { userId }, data: { lastError: RECONNECT_REQUIRED } });
      throw Errors.badRequest('DailyMind lost access to Notion. Please reconnect.');
    }
    await prisma.notionLink.update({
      where: { userId },
      data: {
        encryptedAccessToken: sealSecret(refreshed.access_token, env.TOKEN_ENCRYPTION_KEY),
        ...(refreshed.refresh_token
          ? { encryptedRefreshToken: sealSecret(refreshed.refresh_token, env.TOKEN_ENCRYPTION_KEY) }
          : {}),
      },
    });
    return work(new NotionApi(refreshed.access_token));
  }
}

// ---- Choosing a database ----

/** Databases shared with DailyMind; ones with a date property (importable) first. */
export async function listDatabases(userId: string): Promise<DatabaseSummary[]> {
  const databases = await withApi(userId, (api) => api.listDatabases());
  return databases
    .map(summarizeDatabase)
    .sort((a, b) => Number(Boolean(b.dateProperty)) - Number(Boolean(a.dateProperty)) || a.title.localeCompare(b.title));
}

export async function selectDatabase(userId: string, databaseId: string): Promise<NotionStatus> {
  const database = await withApi(userId, (api) => api.getDatabase(databaseId)).catch((error) => {
    if (error instanceof NotionApiError && error.isNotFound) {
      throw Errors.badRequest('That database is not shared with DailyMind. Share it from Notion and try again.');
    }
    throw error;
  });
  const summary = summarizeDatabase(database);
  if (!summary.dateProperty) {
    throw Errors.badRequest(`"${summary.title}" has no date property, so there are no due dates to import.`);
  }

  const link = await prisma.notionLink.findUnique({ where: { userId } });
  if (link?.databaseId && link.databaseId !== database.id) {
    await removeImportedTasks(userId); // switching databases: the old one's tasks go
  }
  await prisma.notionLink.update({
    where: { userId },
    data: { databaseId: database.id, databaseTitle: summary.title, lastError: null, lastSyncedAt: null },
  });
  await syncUser(userId, { force: true });
  return getStatus(userId);
}

// ---- Disconnecting ----

/** Soft-deletes imported tasks (and their reminders) and forgets their Notion ids. */
async function removeImportedTasks(userId: string): Promise<void> {
  const now = new Date();
  const imported = await prisma.task.findMany({
    where: { userId, notionPageId: { not: null } },
    select: { id: true, deletedAt: true },
  });
  const liveIds = imported.filter((t) => !t.deletedAt).map((t) => t.id);
  await prisma.$transaction([
    prisma.reminder.updateMany({
      where: { userId, taskId: { in: liveIds }, deletedAt: null },
      data: { deletedAt: now, syncVersion: { increment: 1 } },
    }),
    prisma.task.updateMany({
      where: { id: { in: liveIds } },
      data: { deletedAt: now, syncVersion: { increment: 1 } },
    }),
    prisma.task.updateMany({
      where: { userId, notionPageId: { not: null } },
      data: { notionPageId: null, notionEditedAt: null },
    }),
  ]);
}

/**
 * Unlinks Notion. Imported tasks are removed (they live on in Notion). Notion offers no API to
 * revoke a token, so the app also tells the user they can remove DailyMind under
 * Notion → Settings → Connections; the stored token is deleted here either way.
 */
export async function disconnect(userId: string): Promise<void> {
  const link = await prisma.notionLink.findUnique({ where: { userId } });
  if (!link) return;
  await removeImportedTasks(userId);
  await prisma.notionLink.delete({ where: { userId } });
}

// ---- Sync ----

const running = new Map<string, Promise<void>>();

export async function syncUser(userId: string, options: { force?: boolean } = {}): Promise<void> {
  const inFlight = running.get(userId);
  if (inFlight) return inFlight;
  const job = runSync(userId, options.force ?? false).finally(() => running.delete(userId));
  running.set(userId, job);
  return job;
}

async function runSync(userId: string, force: boolean): Promise<void> {
  if (!isNotionAvailable()) return;
  const link = await prisma.notionLink.findUnique({ where: { userId } });
  if (!link?.databaseId || link.lastError === RECONNECT_REQUIRED) return;
  if (!force && link.lastSyncedAt && Date.now() - link.lastSyncedAt.getTime() < MIN_SYNC_INTERVAL_MS) return;
  const databaseId = link.databaseId;

  let pages: NotionPage[];
  let plan: NonNullable<ReturnType<typeof planImport>>;
  try {
    const result = await withApi(userId, async (api) => {
      const database = await api.getDatabase(databaseId);
      const importPlan = planImport(database);
      if (!importPlan) return null;
      return { plan: importPlan, pages: await api.queryDatedPages(databaseId, importPlan.dateProperty) };
    });
    if (!result) {
      await prisma.notionLink.update({ where: { userId }, data: { lastError: 'The database has no date property' } });
      return;
    }
    ({ plan, pages } = result);
  } catch (error) {
    const missing = error instanceof NotionApiError && error.isNotFound;
    await prisma.notionLink
      .update({
        where: { userId },
        data: {
          lastError: missing
            ? DATABASE_MISSING
            : (await prisma.notionLink.findUnique({ where: { userId } }))?.lastError === RECONNECT_REQUIRED
              ? RECONNECT_REQUIRED
              : String((error as Error).message).slice(0, 300),
        },
      })
      .catch(() => undefined);
    if (missing) {
      logger.warn({ userId }, 'Notion database no longer shared');
      return;
    }
    throw error;
  }

  const profileTz = (await prisma.userProfile.findUnique({ where: { userId }, select: { timezone: true } }))?.timezone;
  const tz = profileTz && isValidTimeZone(profileTz) ? profileTz : env.DEFAULT_TIMEZONE;
  const now = new Date();

  const locals = await prisma.task.findMany({
    where: { userId, notionPageId: { not: null } },
    select: { id: true, notionPageId: true, notionEditedAt: true, deletedAt: true, dueAt: true, status: true },
  });
  const localByPage = new Map(locals.map((t) => [t.notionPageId!, t]));
  const seen = new Set<string>();
  let created = 0;
  let updated = 0;
  let failures = 0;

  for (const page of pages) {
    const fields = taskFromPage(page, plan, tz);
    if (!fields) continue;
    seen.add(page.id);
    const local = localByPage.get(page.id);
    const editedAt = new Date(page.last_edited_time);

    try {
      if (!local) {
        const remindAt = defaultReminderAt(fields.dueAt, fields.status, tz, now);
        await prisma.task.create({
          data: {
            userId,
            title: fields.title,
            dueAt: fields.dueAt,
            status: fields.status,
            priority: fields.priority ?? 'MEDIUM',
            completedAt: fields.status === 'COMPLETED' ? editedAt : null,
            description: page.url ? `From Notion: ${page.url}` : 'From Notion',
            notionPageId: page.id,
            notionEditedAt: editedAt,
            ...(remindAt
              ? {
                  reminders: {
                    create: { userId, targetType: ReminderTargetType.TASK, title: fields.title, remindAt },
                  },
                }
              : {}),
          },
        });
        created += 1;
        continue;
      }
      // Deleted in DailyMind: respect that. Unchanged in Notion: keep any edits made here.
      if (local.deletedAt || local.notionEditedAt?.getTime() === editedAt.getTime()) continue;

      const dueChanged = local.dueAt?.getTime() !== fields.dueAt.getTime();
      const finished = fields.status === 'COMPLETED' || fields.status === 'CANCELLED';
      const reminderChange = dueChanged || (finished && local.status !== fields.status);
      const remindAt = reminderChange ? defaultReminderAt(fields.dueAt, fields.status, tz, now) : null;

      await prisma.$transaction([
        prisma.task.update({
          where: { id: local.id },
          data: {
            title: fields.title,
            dueAt: fields.dueAt,
            status: fields.status,
            ...(fields.priority ? { priority: fields.priority } : {}),
            completedAt: fields.status === 'COMPLETED' ? (local.status === 'COMPLETED' ? undefined : editedAt) : null,
            notionEditedAt: editedAt,
            syncVersion: { increment: 1 },
          },
        }),
        ...(reminderChange
          ? [
              prisma.reminder.updateMany({
                where: { taskId: local.id, deletedAt: null },
                data: { deletedAt: now, syncVersion: { increment: 1 } },
              }),
              ...(remindAt
                ? [
                    prisma.reminder.create({
                      data: { userId, targetType: ReminderTargetType.TASK, taskId: local.id, title: fields.title, remindAt },
                    }),
                  ]
                : []),
            ]
          : []),
      ]);
      updated += 1;
    } catch (error) {
      failures += 1;
      logger.warn({ err: error, userId }, 'Notion page import failed');
    }
  }

  // Pages that left the database, lost their date or went to the trash: remove their tasks.
  const gone = locals.filter((t) => !t.deletedAt && !seen.has(t.notionPageId!)).map((t) => t.id);
  if (gone.length) {
    await prisma.$transaction([
      prisma.reminder.updateMany({
        where: { taskId: { in: gone }, deletedAt: null },
        data: { deletedAt: now, syncVersion: { increment: 1 } },
      }),
      prisma.task.updateMany({
        where: { id: { in: gone } },
        data: { deletedAt: now, notionPageId: null, notionEditedAt: null, syncVersion: { increment: 1 } },
      }),
    ]);
  }

  await prisma.notionLink.update({
    where: { userId },
    data: { lastSyncedAt: new Date(), lastError: failures ? `${failures} page(s) did not import` : null },
  });
  logger.info({ userId, pages: pages.length, created, updated, removed: gone.length, failures }, 'Notion import done');
}
