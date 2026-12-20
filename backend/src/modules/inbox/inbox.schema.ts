import { z } from 'zod';
import { isValidTimeZone } from '../../utils/timezone.js';

export const MAX_CAPTURE_CHARS = 20_000;

export const captureSchema = z.object({
  text: z.string().trim().min(1, 'Text is required').max(MAX_CAPTURE_CHARS, 'Text is too long'),
  sourceType: z.enum(['TEXT', 'PASTE', 'SHARE_INTENT']).default('PASTE'),
  sourceLabel: z.string().trim().max(80).optional(),
  timezone: z
    .string()
    .refine(isValidTimeZone, 'Unknown timezone')
    .optional(),
});

export const inboxItemParamsSchema = z.object({
  id: z.string().uuid(),
});

export const listInboxQuerySchema = z.object({
  limit: z.coerce.number().int().min(1).max(100).default(30),
});

export const reviewExtractionSchema = z.object({
  reviewStatus: z.enum(['APPROVED', 'REJECTED', 'SAVED_FOR_LATER']),
  /** The task or event the app created from this suggestion. */
  approvedTargetId: z.string().uuid().optional(),
});
