import { Router } from 'express';
import { rateLimit } from 'express-rate-limit';
import { z } from 'zod';
import { prisma } from '../../config/database.js';
import { env } from '../../config/env.js';
import { requireAuth } from '../../middleware/auth.js';
import { validateRequest } from '../../middleware/validate.js';
import { AiExtractionError, AiUnavailableError, isAiEnabled } from '../../services/aiExtractor.js';
import { askAssistant } from '../../services/assistant/assistant.js';
import { sendSuccess } from '../../utils/apiResponse.js';
import { AppError } from '../../utils/appError.js';
import { isValidTimeZone } from '../../utils/timezone.js';

export const assistantRouter = Router();

assistantRouter.use(requireAuth);

/** AI calls are limited per user on top of the global limiter. */
const assistantLimiter = rateLimit({
  windowMs: 15 * 60 * 1000,
  max: 40,
  standardHeaders: true,
  legacyHeaders: false,
  keyGenerator: (req) => req.auth?.userId ?? 'anonymous',
  message: {
    success: false,
    error: { code: 'RATE_LIMIT_EXCEEDED', message: 'Too many questions. Try again in a few minutes.' },
  },
});

const askSchema = z.object({
  // Long enough for a pasted email or notice.
  message: z.string().trim().min(1, 'Ask something').max(6000),
  history: z
    .array(z.object({ role: z.enum(['user', 'assistant']), text: z.string().max(6000) }))
    .max(20)
    .default([]),
  timezone: z.string().max(64).optional(),
});

assistantRouter.get('/status', (_req, res) => {
  sendSuccess(res, { aiEnabled: isAiEnabled() });
});

/**
 * Answers a question about the user's own tasks and events. Proposed changes come back as
 * `actions`; nothing is changed here. Conversations are not stored.
 */
assistantRouter.post('/ask', assistantLimiter, validateRequest({ body: askSchema }), async (req, res) => {
  if (!isAiEnabled()) {
    throw new AppError('The assistant is not available on this server', 503, 'AI_UNAVAILABLE');
  }
  const userId = req.auth!.userId;
  const body = req.body as z.infer<typeof askSchema>;

  const profileTz = (await prisma.userProfile.findUnique({ where: { userId }, select: { timezone: true } }))?.timezone;
  const timezone = [body.timezone, profileTz, env.DEFAULT_TIMEZONE].find((tz) => tz && isValidTimeZone(tz))!;

  try {
    const answer = await askAssistant({ userId, message: body.message, history: body.history, timezone });
    sendSuccess(res, answer);
  } catch (error) {
    if (error instanceof AiUnavailableError) {
      throw new AppError('The assistant is not available on this server', 503, 'AI_UNAVAILABLE');
    }
    if (error instanceof AiExtractionError) {
      throw new AppError(error.message, 502, 'AI_FAILED');
    }
    throw error;
  }
});
