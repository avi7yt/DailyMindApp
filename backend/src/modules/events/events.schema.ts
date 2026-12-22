import { z } from 'zod';

export const eventIdParamSchema = z.object({
  id: z.uuid('Invalid event ID'),
});

export const listEventsQuerySchema = z.object({
  from: z.iso.datetime().optional(),
  to: z.iso.datetime().optional(),
  categoryId: z.uuid().optional(),
  q: z.string().max(120).optional(),
});

export const createCategorySchema = z.object({
  id: z.uuid().optional(),
  name: z.string().trim().min(1, 'Category name is required').max(60),
  colorHex: z
    .string()
    .regex(/^#[0-9A-Fa-f]{6}$/, 'colorHex must be a 6-digit hex color like #3F51B5')
    .default('#3F51B5'),
  iconName: z.string().max(40).nullable().optional(),
});

const eventReminderInputSchema = z.object({
  id: z.uuid().optional(),
  title: z.string().trim().min(1).max(200).optional(),
  remindAt: z.iso.datetime(),
  minutesBefore: z.number().int().min(0).max(43200).optional(),
});

export const createEventSchema = z
  .object({
    id: z.uuid().optional(),
    categoryId: z.uuid().nullable().optional(),
    title: z.string().trim().min(1, 'Event title is required').max(240),
    description: z.string().max(4000).nullable().optional(),
    location: z.string().max(300).nullable().optional(),
    startsAt: z.iso.datetime('startsAt must be an ISO datetime'),
    endsAt: z.iso.datetime('endsAt must be an ISO datetime'),
    isAllDay: z.boolean().default(false),
    timezone: z.string().min(3).max(64).default('Asia/Kolkata'),
    recurrenceRule: z.string().max(240).nullable().optional(),
    reminders: z.array(eventReminderInputSchema).max(10).optional(),
    status: z.enum(['SCHEDULED', 'COMPLETED', 'CANCELLED']).optional(),
    cancelReason: z.string().trim().max(300).nullable().optional(),
  })
  .refine((data) => new Date(data.endsAt) >= new Date(data.startsAt), {
    message: 'endsAt must be greater than or equal to startsAt',
    path: ['endsAt'],
  });

export const updateEventSchema = z.object({
  categoryId: z.uuid().nullable().optional(),
  title: z.string().trim().min(1).max(240).optional(),
  description: z.string().max(4000).nullable().optional(),
  location: z.string().max(300).nullable().optional(),
  startsAt: z.iso.datetime().optional(),
  endsAt: z.iso.datetime().optional(),
  isAllDay: z.boolean().optional(),
  timezone: z.string().min(3).max(64).optional(),
  recurrenceRule: z.string().max(240).nullable().optional(),
  status: z.enum(['SCHEDULED', 'COMPLETED', 'CANCELLED']).optional(),
  cancelReason: z.string().trim().max(300).nullable().optional(),
});
