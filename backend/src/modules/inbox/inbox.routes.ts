import { Router } from 'express';
import { rateLimit } from 'express-rate-limit';
import { prisma } from '../../config/database.js';
import { env } from '../../config/env.js';
import { requireAuth } from '../../middleware/auth.js';
import { validateRequest } from '../../middleware/validate.js';
import {
  AiExtractionError,
  AiUnavailableError,
  extractItems,
  isAiEnabled,
  type ExtractedItem,
} from '../../services/aiExtractor.js';
import { sendSuccess } from '../../utils/apiResponse.js';
import { AppError, Errors } from '../../utils/appError.js';
import { isValidTimeZone, zonedToUtc } from '../../utils/timezone.js';
import {
  captureSchema,
  inboxItemParamsSchema,
  listInboxQuerySchema,
  reviewExtractionSchema,
} from './inbox.schema.js';

export const inboxRouter = Router();

inboxRouter.use(requireAuth);

const itemInclude = {
  extractions: { orderBy: { createdAt: 'asc' as const } },
};

/** AI calls cost money; cap them per user on top of the global limiter. */
const aiLimiter = rateLimit({
  windowMs: 15 * 60 * 1000,
  max: 30,
  standardHeaders: true,
  legacyHeaders: false,
  keyGenerator: (req) => req.auth?.userId ?? 'anonymous',
  message: {
    success: false,
    error: { code: 'RATE_LIMIT_EXCEEDED', message: 'Too many captures. Try again in a few minutes.' },
  },
});

const aiUnavailable = () =>
  new AppError('AI capture is not available on this server', 503, 'AI_UNAVAILABLE');

inboxRouter.get('/status', (_req, res) => {
  sendSuccess(res, { aiEnabled: isAiEnabled() });
});

inboxRouter.get('/', validateRequest({ query: listInboxQuerySchema }), async (req, res) => {
  const { limit } = req.query as unknown as { limit: number };
  const items = await prisma.inboxItem.findMany({
    where: { userId: req.auth!.userId },
    include: itemInclude,
    orderBy: { submittedAt: 'desc' },
    take: limit,
  });
  sendSuccess(res, items);
});

inboxRouter.post('/', aiLimiter, validateRequest({ body: captureSchema }), async (req, res) => {
  if (!isAiEnabled()) throw aiUnavailable();
  const userId = req.auth!.userId;
  const { text, sourceType, sourceLabel, timezone } = req.body as {
    text: string;
    sourceType: 'TEXT' | 'PASTE' | 'SHARE_INTENT';
    sourceLabel?: string;
    timezone?: string;
  };

  const item = await prisma.inboxItem.create({
    data: {
      userId,
      sourceType,
      sourceLabel: sourceLabel ?? null,
      rawContent: text,
      processingStatus: 'PROCESSING',
    },
  });

  const processed = await processItem(item.id, userId, text, timezone ?? (await userTimezone(userId)));
  sendSuccess(res, processed, 201);
});

inboxRouter.post(
  '/:id/retry',
  aiLimiter,
  validateRequest({ params: inboxItemParamsSchema }),
  async (req, res) => {
    if (!isAiEnabled()) throw aiUnavailable();
    const userId = req.auth!.userId;
    const item = await prisma.inboxItem.findFirst({ where: { id: req.params.id as string, userId } });
    if (!item) throw Errors.notFound('Inbox item');
    if (!item.rawContent) throw Errors.badRequest('Nothing to process');

    await prisma.$transaction([
      prisma.aIExtraction.deleteMany({ where: { inboxItemId: item.id, userId, reviewStatus: 'PENDING_REVIEW' } }),
      prisma.inboxItem.update({
        where: { id: item.id },
        data: { processingStatus: 'PROCESSING', errorMessage: null },
      }),
    ]);
    const processed = await processItem(item.id, userId, item.rawContent, await userTimezone(userId));
    sendSuccess(res, processed);
  }
);

inboxRouter.patch(
  '/extractions/:id',
  validateRequest({ params: inboxItemParamsSchema, body: reviewExtractionSchema }),
  async (req, res) => {
    const userId = req.auth!.userId;
    const { reviewStatus, approvedTargetId } = req.body as {
      reviewStatus: 'APPROVED' | 'REJECTED' | 'SAVED_FOR_LATER';
      approvedTargetId?: string;
    };
    const extraction = await prisma.aIExtraction.findFirst({ where: { id: req.params.id as string, userId } });
    if (!extraction) throw Errors.notFound('Suggestion');

    const updated = await prisma.aIExtraction.update({
      where: { id: extraction.id },
      data: {
        reviewStatus,
        approvedTargetId: reviewStatus === 'APPROVED' ? (approvedTargetId ?? null) : null,
      },
    });

    // Once nothing is left to review, close the inbox item.
    const remaining = await prisma.aIExtraction.count({
      where: { inboxItemId: extraction.inboxItemId, userId, reviewStatus: 'PENDING_REVIEW' },
    });
    if (remaining === 0) {
      const approved = await prisma.aIExtraction.count({
        where: { inboxItemId: extraction.inboxItemId, userId, reviewStatus: 'APPROVED' },
      });
      await prisma.inboxItem.update({
        where: { id: extraction.inboxItemId },
        data: { reviewStatus: approved > 0 ? 'APPROVED' : 'REJECTED' },
      });
    }

    sendSuccess(res, updated);
  }
);

inboxRouter.delete('/:id', validateRequest({ params: inboxItemParamsSchema }), async (req, res) => {
  const { count } = await prisma.inboxItem.deleteMany({
    where: { id: req.params.id as string, userId: req.auth!.userId },
  });
  if (count === 0) throw Errors.notFound('Inbox item');
  sendSuccess(res, { deleted: true });
});

async function userTimezone(userId: string): Promise<string> {
  const profile = await prisma.userProfile.findUnique({ where: { userId }, select: { timezone: true } });
  // Older profiles may hold a timezone this runtime can't read; never let that break capture.
  const tz = profile?.timezone;
  return tz && isValidTimeZone(tz) ? tz : env.DEFAULT_TIMEZONE;
}

/** Runs extraction for one inbox item and stores the suggestions. Failures are stored, not thrown. */
async function processItem(itemId: string, userId: string, text: string, timezone: string) {
  try {
    const items = await extractItems(text, timezone);
    const rows = await Promise.all(items.map((item) => toExtractionRow(item, userId, itemId, timezone)));
    await prisma.$transaction([
      ...(rows.length > 0 ? [prisma.aIExtraction.createMany({ data: rows })] : []),
      prisma.inboxItem.update({
        where: { id: itemId },
        data: {
          processingStatus: 'COMPLETED',
          processedAt: new Date(),
          errorMessage: null,
          // Nothing found means nothing to review.
          ...(rows.length === 0 ? { reviewStatus: 'REJECTED' as const } : {}),
        },
      }),
    ]);
  } catch (error) {
    if (error instanceof AiUnavailableError) {
      await prisma.inboxItem.update({
        where: { id: itemId },
        data: { processingStatus: 'FAILED', errorMessage: 'AI capture is not available right now.' },
      });
      throw aiUnavailable();
    }
    if (!(error instanceof AiExtractionError)) {
      await prisma.inboxItem.update({
        where: { id: itemId },
        data: { processingStatus: 'FAILED', errorMessage: "Couldn't read that. Try again." },
      });
      throw error;
    }
    await prisma.inboxItem.update({
      where: { id: itemId },
      data: { processingStatus: 'FAILED', errorMessage: error.message },
    });
  }
  return prisma.inboxItem.findUniqueOrThrow({ where: { id: itemId }, include: itemInclude });
}

const HOUR_MS = 60 * 60 * 1000;

/** Turns the AI's wall-clock strings into stored UTC times and adds duplicate/conflict hints. */
export async function toExtractionRow(item: ExtractedItem, userId: string, inboxItemId: string, timezone: string) {
  const isEvent = item.kind === 'EVENT';
  const hasTime = item.date !== null && item.startTime !== null;
  let start: Date | null = null;
  let end: Date | null = null;

  if (item.date) {
    if (item.startTime) {
      start = zonedToUtc(item.date, item.startTime, timezone);
      const endDate = item.endDate ?? item.date;
      end = item.endTime ? zonedToUtc(endDate, item.endTime, timezone) : null;
      if (isEvent && start && (!end || end <= start)) end = new Date(start.getTime() + HOUR_MS);
    } else if (isEvent) {
      // All-day event: local midnight to the midnight after the last day.
      start = zonedToUtc(item.date, '00:00', timezone);
      const last = zonedToUtc(item.endDate ?? item.date, '00:00', timezone);
      end = last ? new Date(last.getTime() + 24 * HOUR_MS) : null;
    } else {
      // A due date without a time means "by the end of that day".
      start = zonedToUtc(item.date, '23:59', timezone);
    }
  }

  const title = item.title.trim().slice(0, 200) || 'Untitled';
  const ambiguityReason =
    item.ambiguityReason ?? (item.date && !start ? 'Date could not be understood' : isEvent && !item.date ? 'No date given' : null);

  const duplicate = await prisma.task.findFirst({
    where: { userId, deletedAt: null, title: { equals: title, mode: 'insensitive' } },
    select: { id: true },
  });
  const conflict =
    isEvent && start && end && hasTime
      ? await prisma.event.findFirst({
          where: { userId, deletedAt: null, startsAt: { lt: end }, endsAt: { gt: start } },
          select: { id: true },
        })
      : null;

  return {
    userId,
    inboxItemId,
    kind: item.kind,
    title,
    description: item.description?.trim().slice(0, 1000) || null,
    suggestedDate: start,
    suggestedEndDate: end,
    isAllDay: item.date !== null && item.startTime === null,
    timezone,
    priority: item.priority,
    confidenceScore: Math.min(1, Math.max(0, item.confidence)),
    isAmbiguous: ambiguityReason !== null,
    ambiguityReason,
    hasConflict: conflict !== null,
    possibleDuplicateOfId: duplicate?.id ?? null,
    rawStructuredJson: item,
  };
}
