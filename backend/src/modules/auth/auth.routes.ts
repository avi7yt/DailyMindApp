import { Router } from 'express';
import { requireAuth } from '../../middleware/auth.js';
import { validateRequest } from '../../middleware/validate.js';
import { sendSuccess } from '../../utils/apiResponse.js';
import { devAuthSchema, googleAuthSchema, refreshTokenSchema } from './auth.schema.js';
import {
  authenticateDevSession,
  authenticateWithGoogle,
  revokeSession,
  rotateRefreshToken,
} from './auth.service.js';

export const authRouter = Router();

authRouter.post(
  '/google',
  validateRequest({ body: googleAuthSchema }),
  async (req, res) => {
    const result = await authenticateWithGoogle({
      ...req.body,
      ipAddress: req.ip,
      userAgent: req.get('user-agent'),
    });
    sendSuccess(res, result, 200);
  }
);

authRouter.post(
  '/dev-session',
  validateRequest({ body: devAuthSchema }),
  async (req, res) => {
    const result = await authenticateDevSession({
      ...req.body,
      ipAddress: req.ip,
      userAgent: req.get('user-agent'),
    });
    sendSuccess(res, result, 200);
  }
);

authRouter.post(
  '/refresh',
  validateRequest({ body: refreshTokenSchema }),
  async (req, res) => {
    const result = await rotateRefreshToken({
      refreshToken: req.body.refreshToken,
      ipAddress: req.ip,
      userAgent: req.get('user-agent'),
    });
    sendSuccess(res, result, 200);
  }
);

authRouter.post('/logout', requireAuth, async (req, res) => {
  await revokeSession({
    userId: req.auth!.userId,
    sessionId: req.auth!.sessionId,
    ipAddress: req.ip,
    userAgent: req.get('user-agent'),
  });
  sendSuccess(res, { loggedOut: true }, 200);
});
