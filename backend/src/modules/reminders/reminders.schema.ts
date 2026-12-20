import { z } from 'zod';
import { ReminderStatus, ReminderTargetType } from '../../generated/prisma/enums.js';

export const reminderIdParamSchema = z.object({
  id: z.uuid('Invalid reminder ID'),
});

export const listRemindersQuerySchema = z.object({
  status: z
    .enum([
      ReminderStatus.SCHEDULED,
      ReminderStatus.TRIGGERED,
      ReminderStatus.SNOOZED,
      ReminderStatus.COMPLETED,
      ReminderStatus.CANCELLED,
    ])
    .optional(),
  taskId: z.uuid().optional(),
  eventId: z.uuid().optional(),
});

export const createReminderSchema = z
  .object({
    id: z.uuid().optional(),
    targetType: z.enum([ReminderTargetType.TASK, ReminderTargetType.EVENT]),
    taskId: z.uuid().nullable().optional(),
    eventId: z.uuid().nullable().optional(),
    title: z.string().trim().min(1, 'Reminder title is required').max(200),
    remindAt: z.iso.datetime('remindAt must be an ISO datetime'),
    minutesBefore: z.number().int().min(0).max(43200).nullable().optional(),
  })
  .refine(
    (data) =>
      (data.targetType === ReminderTargetType.TASK && Boolean(data.taskId) && !data.eventId) ||
      (data.targetType === ReminderTargetType.EVENT && Boolean(data.eventId) && !data.taskId),
    {
      message: 'Provide taskId for TASK reminders or eventId for EVENT reminders',
      path: ['targetType'],
    }
  );

export const updateReminderSchema = z.object({
  title: z.string().trim().min(1).max(200).optional(),
  remindAt: z.iso.datetime().optional(),
  status: z
    .enum([
      ReminderStatus.SCHEDULED,
      ReminderStatus.TRIGGERED,
      ReminderStatus.SNOOZED,
      ReminderStatus.COMPLETED,
      ReminderStatus.CANCELLED,
    ])
    .optional(),
  snoozedUntil: z.iso.datetime().nullable().optional(),
});
