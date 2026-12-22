import { Router } from 'express';
import { prisma } from '../../config/database.js';
import { ReminderTargetType } from '../../generated/prisma/enums.js';
import { requireAuth } from '../../middleware/auth.js';
import { requestSync as requestGoogleSync } from '../../services/googleCalendar/sync.js';
import { validateRequest } from '../../middleware/validate.js';
import { sendSuccess } from '../../utils/apiResponse.js';
import { Errors } from '../../utils/appError.js';
import {
  createCategorySchema,
  createEventSchema,
  eventIdParamSchema,
  listEventsQuerySchema,
  updateEventSchema,
} from './events.schema.js';

export const eventsRouter = Router();

eventsRouter.use(requireAuth);

const eventInclude = {
  category: true,
  reminders: {
    where: { deletedAt: null },
    orderBy: { remindAt: 'asc' as const },
  },
};

eventsRouter.get('/categories', async (req, res) => {
  const categories = await prisma.eventCategory.findMany({
    where: { userId: req.auth!.userId, deletedAt: null },
    orderBy: { name: 'asc' },
  });
  sendSuccess(res, categories);
});

eventsRouter.post(
  '/categories',
  validateRequest({ body: createCategorySchema }),
  async (req, res) => {
    const userId = req.auth!.userId;
    const category = await prisma.eventCategory.upsert({
      where: {
        userId_name: { userId, name: req.body.name },
      },
      update: {
        colorHex: req.body.colorHex,
        iconName: req.body.iconName ?? null,
        deletedAt: null,
        syncVersion: { increment: 1 },
      },
      create: {
        ...(req.body.id ? { id: req.body.id } : {}),
        userId,
        name: req.body.name,
        colorHex: req.body.colorHex,
        iconName: req.body.iconName ?? null,
      },
    });
    sendSuccess(res, category, 201);
  }
);

eventsRouter.get(
  '/',
  validateRequest({ query: listEventsQuerySchema }),
  async (req, res) => {
    const userId = req.auth!.userId;
    const { from, to, categoryId, q } = req.query as {
      from?: string;
      to?: string;
      categoryId?: string;
      q?: string;
    };

    const events = await prisma.event.findMany({
      where: {
        userId,
        deletedAt: null,
        ...(categoryId ? { categoryId } : {}),
        ...(from ? { endsAt: { gte: new Date(from) } } : {}),
        ...(to ? { startsAt: { lte: new Date(to) } } : {}),
        ...(q
          ? {
              OR: [
                { title: { contains: q, mode: 'insensitive' } },
                { description: { contains: q, mode: 'insensitive' } },
                { location: { contains: q, mode: 'insensitive' } },
              ],
            }
          : {}),
      },
      include: eventInclude,
      orderBy: { startsAt: 'asc' },
    });

    sendSuccess(res, events, 200, { total: events.length });
  }
);

eventsRouter.post(
  '/',
  validateRequest({ body: createEventSchema }),
  async (req, res) => {
    const userId = req.auth!.userId;
    const body = req.body;

    if (body.id) {
      const existing = await prisma.event.findUnique({
        where: { id: body.id },
        include: eventInclude,
      });
      if (existing) {
        if (existing.userId !== userId) {
          throw Errors.forbidden('Event ID belongs to another user');
        }
        sendSuccess(res, existing, 200);
        return;
      }
    }

    if (body.categoryId) {
      const category = await prisma.eventCategory.findFirst({
        where: { id: body.categoryId, userId, deletedAt: null },
      });
      if (!category) {
        throw Errors.badRequest('Invalid categoryId');
      }
    }

    const created = await prisma.$transaction(async (tx) => {
      const event = await tx.event.create({
        data: {
          ...(body.id ? { id: body.id } : {}),
          userId,
          categoryId: body.categoryId ?? null,
          title: body.title,
          description: body.description ?? null,
          location: body.location ?? null,
          startsAt: new Date(body.startsAt),
          endsAt: new Date(body.endsAt),
          isAllDay: body.isAllDay,
          timezone: body.timezone,
          recurrenceRule: body.recurrenceRule ?? null,
          ...(body.status && body.status !== 'SCHEDULED'
            ? { status: body.status, statusAt: new Date(), cancelReason: body.status === 'CANCELLED' ? (body.cancelReason || null) : null }
            : {}),
        },
      });

      if (body.reminders?.length) {
        await tx.reminder.createMany({
          data: body.reminders.map((rem: { id?: string; title?: string; remindAt: string; minutesBefore?: number }) => ({
            ...(rem.id ? { id: rem.id } : {}),
            userId,
            targetType: ReminderTargetType.EVENT,
            eventId: event.id,
            title: rem.title ?? body.title,
            remindAt: new Date(rem.remindAt),
            minutesBefore: rem.minutesBefore ?? null,
          })),
        });
      }

      return tx.event.findUniqueOrThrow({
        where: { id: event.id },
        include: eventInclude,
      });
    });

    requestGoogleSync(userId);
    sendSuccess(res, created, 201);
  }
);

eventsRouter.get(
  '/:id',
  validateRequest({ params: eventIdParamSchema }),
  async (req, res) => {
    const event = await prisma.event.findFirst({
      where: {
        id: req.params.id,
        userId: req.auth!.userId,
        deletedAt: null,
      },
      include: eventInclude,
    });

    if (!event) {
      throw Errors.notFound('Event');
    }

    sendSuccess(res, event);
  }
);

/**
 * Status fields for an update. A reason is kept only while the event is cancelled, and
 * statusAt moves only when the status really changes (a re-sent edit keeps the old time).
 */
function statusChange(
  existing: { status: string; cancelReason: string | null },
  status: 'SCHEDULED' | 'COMPLETED' | 'CANCELLED' | undefined,
  cancelReason: string | null | undefined,
) {
  if (status === undefined) return {};
  const reason = status === 'CANCELLED' ? (cancelReason === undefined ? existing.cancelReason : cancelReason || null) : null;
  return {
    status,
    cancelReason: reason,
    ...(status !== existing.status ? { statusAt: new Date() } : {}),
  };
}

eventsRouter.patch(
  '/:id',
  validateRequest({ params: eventIdParamSchema, body: updateEventSchema }),
  async (req, res) => {
    const userId = req.auth!.userId;
    const eventId = req.params.id!;

    const existing = await prisma.event.findFirst({
      where: { id: eventId, userId, deletedAt: null },
    });
    if (!existing) {
      throw Errors.notFound('Event');
    }

    const body = req.body;
    const nextStartsAt = body.startsAt ? new Date(body.startsAt) : existing.startsAt;
    const nextEndsAt = body.endsAt ? new Date(body.endsAt) : existing.endsAt;

    if (nextEndsAt < nextStartsAt) {
      throw Errors.badRequest('endsAt must be greater than or equal to startsAt');
    }

    if (body.categoryId) {
      const category = await prisma.eventCategory.findFirst({
        where: { id: body.categoryId, userId, deletedAt: null },
      });
      if (!category) {
        throw Errors.badRequest('Invalid categoryId');
      }
    }

    const updated = await prisma.event.update({
      where: { id: eventId },
      data: {
        ...(body.categoryId !== undefined ? { categoryId: body.categoryId } : {}),
        ...(body.title !== undefined ? { title: body.title } : {}),
        ...(body.description !== undefined ? { description: body.description } : {}),
        ...(body.location !== undefined ? { location: body.location } : {}),
        ...(body.startsAt !== undefined ? { startsAt: nextStartsAt } : {}),
        ...(body.endsAt !== undefined ? { endsAt: nextEndsAt } : {}),
        ...(body.isAllDay !== undefined ? { isAllDay: body.isAllDay } : {}),
        ...(body.timezone !== undefined ? { timezone: body.timezone } : {}),
        ...(body.recurrenceRule !== undefined ? { recurrenceRule: body.recurrenceRule } : {}),
        ...statusChange(existing, body.status, body.cancelReason),
        syncVersion: { increment: 1 },
      },
      include: eventInclude,
    });

    requestGoogleSync(userId);
    sendSuccess(res, updated);
  }
);

eventsRouter.delete(
  '/:id',
  validateRequest({ params: eventIdParamSchema }),
  async (req, res) => {
    const userId = req.auth!.userId;
    const eventId = req.params.id!;

    const existing = await prisma.event.findFirst({
      where: { id: eventId, userId, deletedAt: null },
    });
    if (!existing) {
      throw Errors.notFound('Event');
    }

    const now = new Date();
    await prisma.$transaction([
      prisma.event.update({
        where: { id: eventId },
        data: { deletedAt: now, syncVersion: { increment: 1 } },
      }),
      prisma.reminder.updateMany({
        where: { eventId, userId, deletedAt: null },
        data: { deletedAt: now, syncVersion: { increment: 1 } },
      }),
    ]);

    requestGoogleSync(userId);
    sendSuccess(res, { id: eventId, deleted: true });
  }
);
