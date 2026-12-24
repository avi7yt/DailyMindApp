import { Router } from 'express';
import { z } from 'zod';
import { requireAuth } from '../../middleware/auth.js';
import { validateRequest } from '../../middleware/validate.js';
import { recordAuditLog } from '../../services/auditService.js';
import {
  connect,
  disconnect,
  getStatus,
  syncUser,
} from '../../services/googleCalendar/sync.js';
import {
  authorizeUrl as notionAuthorizeUrl,
  disconnect as disconnectNotion,
  getStatus as getNotionStatus,
  handleCallback as handleNotionCallback,
  listDatabases as listNotionDatabases,
  selectDatabase as selectNotionDatabase,
  syncUser as syncNotionUser,
} from '../../services/notion/sync.js';
import {
  connect as connectGmail,
  disconnect as disconnectGmail,
  getStatus as getGmailStatus,
  scanUser as scanGmail,
  startScan as startGmailScan,
} from '../../services/gmail/sync.js';
import {
  disable as disableEmailForward,
  enable as enableEmailForward,
  getStatus as getEmailForwardStatus,
  markConfirmed as markEmailForwardConfirmed,
  regenerate as regenerateEmailForward,
} from '../../services/emailForward/service.js';
import { logger } from '../../config/logger.js';
import { sendSuccess } from '../../utils/apiResponse.js';
import type { Request, Response } from 'express';

export const integrationsRouter = Router();

integrationsRouter.use(requireAuth);

const connectSchema = z.object({
  serverAuthCode: z.string().min(10).max(2048),
});

integrationsRouter.get('/google-calendar', async (req, res) => {
  sendSuccess(res, await getStatus(req.auth!.userId));
});

integrationsRouter.post(
  '/google-calendar/connect',
  validateRequest({ body: connectSchema }),
  async (req, res) => {
    const userId = req.auth!.userId;
    const status = await connect(userId, req.body.serverAuthCode);
    await recordAuditLog({ userId, action: 'integration.google_calendar.connect', resource: 'GoogleCalendarLink' });
    sendSuccess(res, status);
  }
);

/** Runs a sync now (skipped if one ran in the last few seconds) and returns the status. */
integrationsRouter.post('/google-calendar/sync', async (req, res) => {
  const userId = req.auth!.userId;
  await syncUser(userId);
  sendSuccess(res, await getStatus(userId));
});

integrationsRouter.delete('/google-calendar', async (req, res) => {
  const userId = req.auth!.userId;
  await disconnect(userId);
  await recordAuditLog({ userId, action: 'integration.google_calendar.disconnect', resource: 'GoogleCalendarLink' });
  sendSuccess(res, await getStatus(userId));
});

// ---- Gmail: read-only scan of recent inbox mail into Inbox suggestions ----

/** Email forwarding: the user's private DailyMind address and Gmail's setup code. */
integrationsRouter.get('/email-forward', async (req, res) => {
  sendSuccess(res, await getEmailForwardStatus(req.auth!.userId));
});

integrationsRouter.post('/email-forward', async (req, res) => {
  const userId = req.auth!.userId;
  const status = await enableEmailForward(userId);
  await recordAuditLog({ userId, action: 'integration.email_forward.enable', resource: 'EmailForwardAddress' });
  sendSuccess(res, status);
});

integrationsRouter.post('/email-forward/regenerate', async (req, res) => {
  const userId = req.auth!.userId;
  const status = await regenerateEmailForward(userId);
  await recordAuditLog({ userId, action: 'integration.email_forward.regenerate', resource: 'EmailForwardAddress' });
  sendSuccess(res, status);
});

integrationsRouter.post('/email-forward/confirmed', async (req, res) => {
  const userId = req.auth!.userId;
  const status = await markEmailForwardConfirmed(userId);
  await recordAuditLog({ userId, action: 'integration.email_forward.confirm', resource: 'EmailForwardAddress' });
  sendSuccess(res, status);
});

integrationsRouter.delete('/email-forward', async (req, res) => {
  const userId = req.auth!.userId;
  await disableEmailForward(userId);
  await recordAuditLog({ userId, action: 'integration.email_forward.disable', resource: 'EmailForwardAddress' });
  sendSuccess(res, { disabled: true });
});

integrationsRouter.get('/gmail', async (req, res) => {
  sendSuccess(res, await getGmailStatus(req.auth!.userId));
});

integrationsRouter.post('/gmail/connect', validateRequest({ body: connectSchema }), async (req, res) => {
  const userId = req.auth!.userId;
  const status = await connectGmail(userId, req.body.serverAuthCode);
  await recordAuditLog({ userId, action: 'integration.gmail.connect', resource: 'GmailLink' });
  sendSuccess(res, status);
});

/**
 * Scans recent mail. `?wait=true` (Scan now, Inbox refresh) waits for the scan and always runs it;
 * without it the scan starts in the background and is skipped if one ran in the last few minutes.
 */
integrationsRouter.post('/gmail/sync', async (req, res) => {
  const userId = req.auth!.userId;
  if (req.query.wait === 'true') {
    const result = await scanGmail(userId, { force: true }).catch((error) => {
      logger.warn({ err: error, userId }, 'Gmail scan failed');
      return null;
    });
    // `found`: important emails this scan added to Inbox.
    sendSuccess(res, { ...(await getGmailStatus(userId)), found: result?.important ?? 0 });
    return;
  }
  startGmailScan(userId);
  sendSuccess(res, await getGmailStatus(userId));
});

integrationsRouter.delete('/gmail', async (req, res) => {
  const userId = req.auth!.userId;
  await disconnectGmail(userId);
  await recordAuditLog({ userId, action: 'integration.gmail.disconnect', resource: 'GmailLink' });
  sendSuccess(res, await getGmailStatus(userId));
});

// ---- Notion (read-only task import) ----

const notionDatabaseSchema = z.object({
  databaseId: z.string().min(8).max(64),
});

integrationsRouter.get('/notion', async (req, res) => {
  sendSuccess(res, await getNotionStatus(req.auth!.userId));
});

/** The Notion consent page to open in the browser. */
integrationsRouter.get('/notion/authorize', async (req, res) => {
  sendSuccess(res, { url: notionAuthorizeUrl(req.auth!.userId) });
});

integrationsRouter.get('/notion/databases', async (req, res) => {
  sendSuccess(res, await listNotionDatabases(req.auth!.userId));
});

integrationsRouter.put(
  '/notion/database',
  validateRequest({ body: notionDatabaseSchema }),
  async (req, res) => {
    const userId = req.auth!.userId;
    const status = await selectNotionDatabase(userId, req.body.databaseId);
    await recordAuditLog({ userId, action: 'integration.notion.database_selected', resource: 'NotionLink' });
    sendSuccess(res, status);
  }
);

/** Imports now (skipped if one ran in the last few seconds) and returns the status. */
integrationsRouter.post('/notion/sync', async (req, res) => {
  const userId = req.auth!.userId;
  // A failed import is reported through the status (needsReconnect, databaseMissing).
  await syncNotionUser(userId).catch((error) => logger.warn({ err: error, userId }, 'Notion sync failed'));
  sendSuccess(res, await getNotionStatus(userId));
});

integrationsRouter.delete('/notion', async (req, res) => {
  const userId = req.auth!.userId;
  await disconnectNotion(userId);
  await recordAuditLog({ userId, action: 'integration.notion.disconnect', resource: 'NotionLink' });
  sendSuccess(res, await getNotionStatus(userId));
});

/**
 * Where Notion sends the browser after the consent page. Public (no app session in a browser);
 * the sealed `state` ties it to the user who started. Ends by opening the app.
 */
export async function notionCallbackHandler(req: Request, res: Response): Promise<void> {
  const query = req.query as { code?: string; state?: string; error?: string };
  const target = await handleNotionCallback(query).catch((error) => {
    logger.warn({ err: error }, 'Notion callback failed');
    return 'dailymind://integrations/notion?result=error';
  });
  res.redirect(302, target);
}
