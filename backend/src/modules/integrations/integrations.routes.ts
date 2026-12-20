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
import { sendSuccess } from '../../utils/apiResponse.js';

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
