import { Router } from 'express';
import { prisma } from '../../config/database.js';
import { ReminderStatus, ReminderTargetType } from '../../generated/prisma/enums.js';
import { requireAuth } from '../../middleware/auth.js';
import { validateRequest } from '../../middleware/validate.js';
import { sendSuccess } from '../../utils/apiResponse.js';
import { Errors } from '../../utils/appError.js';
import {
  createReminderSchema,
  listRemindersQuerySchema,
  reminderIdParamSchema,
  updateReminderSchema,
} from './reminders.schema.js';

export const remindersRouter = Router();

remindersRouter.use(requireAuth);

remindersRouter.get(
  '/',
  validateRequest({ query: listRemindersQuerySchema }),
  async (req, res) => {
    const userId = req.auth!.userId;
    const { status, taskId, eventId } = req.query as {
      status?: ReminderStatus;
      taskId?: string;
      eventId?: string;
    };

    const reminders = await prisma.reminder.findMany({
      where: {
        userId,
        deletedAt: null,
        ...(status ? { status } : {}),
        ...(taskId ? { taskId } : {}),
        ...(eventId ? { eventId } : {}),
      },
      orderBy: { remindAt: 'asc' },
    });

    sendSuccess(res, reminders, 200, { total: reminders.length });
  }
);

remindersRouter.post(
  '/',
  validateRequest({ body: createReminderSchema }),
  async (req, res) => {
    const userId = req.auth!.userId;
    const body = req.body;

    if (body.id) {
      const existing = await prisma.reminder.findUnique({ where: { id: body.id } });
      if (existing) {
        if (existing.userId !== userId) {
          throw Errors.forbidden('Reminder ID belongs to another user');
        }
        sendSuccess(res, existing, 200);
        return;
      }
    }

    if (body.targetType === ReminderTargetType.TASK) {
      const task = await prisma.task.findFirst({
        where: { id: body.taskId, userId, deletedAt: null },
      });
      if (!task) {
        throw Errors.notFound('Target task');
      }
    } else {
      const event = await prisma.event.findFirst({
        where: { id: body.eventId, userId, deletedAt: null },
      });
      if (!event) {
        throw Errors.notFound('Target event');
      }
    }

    const reminder = await prisma.reminder.create({
      data: {
        ...(body.id ? { id: body.id } : {}),
        userId,
        targetType: body.targetType,
        taskId: body.taskId ?? null,
        eventId: body.eventId ?? null,
        title: body.title,
        remindAt: new Date(body.remindAt),
        minutesBefore: body.minutesBefore ?? null,
      },
    });

    sendSuccess(res, reminder, 201);
  }
);

remindersRouter.patch(
  '/:id',
  validateRequest({ params: reminderIdParamSchema, body: updateReminderSchema }),
  async (req, res) => {
    const userId = req.auth!.userId;
    const reminderId = req.params.id!;

    const existing = await prisma.reminder.findFirst({
      where: { id: reminderId, userId, deletedAt: null },
    });
    if (!existing) {
      throw Errors.notFound('Reminder');
    }

    const body = req.body;
    const updated = await prisma.reminder.update({
      where: { id: reminderId },
      data: {
        ...(body.title !== undefined ? { title: body.title } : {}),
        ...(body.remindAt !== undefined ? { remindAt: new Date(body.remindAt) } : {}),
        ...(body.status !== undefined ? { status: body.status } : {}),
        ...(body.snoozedUntil !== undefined
          ? { snoozedUntil: body.snoozedUntil ? new Date(body.snoozedUntil) : null }
          : {}),
        syncVersion: { increment: 1 },
      },
    });

    sendSuccess(res, updated);
  }
);

remindersRouter.delete(
  '/:id',
  validateRequest({ params: reminderIdParamSchema }),
  async (req, res) => {
    const userId = req.auth!.userId;
    const reminderId = req.params.id!;

    const existing = await prisma.reminder.findFirst({
      where: { id: reminderId, userId, deletedAt: null },
    });
    if (!existing) {
      throw Errors.notFound('Reminder');
    }

    await prisma.reminder.update({
      where: { id: reminderId },
      data: { deletedAt: new Date(), syncVersion: { increment: 1 } },
    });

    sendSuccess(res, { id: reminderId, deleted: true });
  }
);
