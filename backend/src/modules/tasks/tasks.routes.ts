import { Router } from 'express';
import { prisma } from '../../config/database.js';
import { ReminderTargetType, TaskStatus } from '../../generated/prisma/enums.js';
import { requireAuth } from '../../middleware/auth.js';
import { validateRequest } from '../../middleware/validate.js';
import { sendSuccess } from '../../utils/apiResponse.js';
import { Errors } from '../../utils/appError.js';
import {
  createSubtaskSchema,
  createTaskSchema,
  listTasksQuerySchema,
  subtaskParamsSchema,
  taskIdParamSchema,
  updateSubtaskSchema,
  updateTaskSchema,
} from './tasks.schema.js';

export const tasksRouter = Router();

tasksRouter.use(requireAuth);

const taskInclude = {
  subtasks: {
    where: { deletedAt: null },
    orderBy: [{ sortOrder: 'asc' as const }, { createdAt: 'asc' as const }],
  },
  reminders: {
    where: { deletedAt: null },
    orderBy: { remindAt: 'asc' as const },
  },
};

tasksRouter.get(
  '/',
  validateRequest({ query: listTasksQuerySchema }),
  async (req, res) => {
    const userId = req.auth!.userId;
    const { status, priority, category, q, sortBy } = req.query as {
      status?: TaskStatus;
      priority?: 'LOW' | 'MEDIUM' | 'HIGH' | 'URGENT';
      category?: string;
      q?: string;
      sortBy?: 'dueAt' | 'updatedAt' | 'createdAt' | 'priority';
    };

    const orderBy =
      sortBy === 'updatedAt'
        ? [{ updatedAt: 'desc' as const }]
        : sortBy === 'createdAt'
          ? [{ createdAt: 'desc' as const }]
          : sortBy === 'priority'
            ? [{ priority: 'desc' as const }, { dueAt: 'asc' as const }]
            : [{ dueAt: 'asc' as const }, { createdAt: 'desc' as const }];

    const tasks = await prisma.task.findMany({
      where: {
        userId,
        deletedAt: null,
        ...(status ? { status } : {}),
        ...(priority ? { priority } : {}),
        ...(category ? { category } : {}),
        ...(q
          ? {
              OR: [
                { title: { contains: q, mode: 'insensitive' } },
                { description: { contains: q, mode: 'insensitive' } },
              ],
            }
          : {}),
      },
      include: taskInclude,
      orderBy,
    });

    sendSuccess(res, tasks, 200, { total: tasks.length });
  }
);

tasksRouter.post(
  '/',
  validateRequest({ body: createTaskSchema }),
  async (req, res) => {
    const userId = req.auth!.userId;
    const body = req.body;

    if (body.id) {
      const existing = await prisma.task.findUnique({
        where: { id: body.id },
        include: taskInclude,
      });
      if (existing) {
        if (existing.userId !== userId) {
          throw Errors.forbidden('Task ID belongs to another user');
        }
        sendSuccess(res, existing, 200);
        return;
      }
    }

    const created = await prisma.$transaction(async (tx) => {
      const task = await tx.task.create({
        data: {
          ...(body.id ? { id: body.id } : {}),
          userId,
          title: body.title,
          description: body.description ?? null,
          status: body.status,
          priority: body.priority,
          dueAt: body.dueAt ? new Date(body.dueAt) : null,
          completedAt: body.status === TaskStatus.COMPLETED ? new Date() : null,
          category: body.category ?? null,
          tags: body.tags ?? [],
        },
      });

      if (body.subtasks?.length) {
        await tx.subtask.createMany({
          data: body.subtasks.map((st: { id?: string; title: string; isCompleted: boolean; sortOrder: number }, idx: number) => ({
            ...(st.id ? { id: st.id } : {}),
            userId,
            taskId: task.id,
            title: st.title,
            isCompleted: st.isCompleted,
            sortOrder: st.sortOrder ?? idx,
          })),
        });
      }

      if (body.reminders?.length) {
        await tx.reminder.createMany({
          data: body.reminders.map((rem: { id?: string; title?: string; remindAt: string; minutesBefore?: number }) => ({
            ...(rem.id ? { id: rem.id } : {}),
            userId,
            targetType: ReminderTargetType.TASK,
            taskId: task.id,
            title: rem.title ?? body.title,
            remindAt: new Date(rem.remindAt),
            minutesBefore: rem.minutesBefore ?? null,
          })),
        });
      }

      return tx.task.findUniqueOrThrow({
        where: { id: task.id },
        include: taskInclude,
      });
    });

    sendSuccess(res, created, 201);
  }
);

tasksRouter.get(
  '/:id',
  validateRequest({ params: taskIdParamSchema }),
  async (req, res) => {
    const task = await prisma.task.findFirst({
      where: {
        id: req.params.id,
        userId: req.auth!.userId,
        deletedAt: null,
      },
      include: taskInclude,
    });

    if (!task) {
      throw Errors.notFound('Task');
    }

    sendSuccess(res, task);
  }
);

tasksRouter.patch(
  '/:id',
  validateRequest({ params: taskIdParamSchema, body: updateTaskSchema }),
  async (req, res) => {
    const userId = req.auth!.userId;
    const taskId = req.params.id!;

    const existing = await prisma.task.findFirst({
      where: { id: taskId, userId, deletedAt: null },
    });
    if (!existing) {
      throw Errors.notFound('Task');
    }

    const body = req.body;
    const nextCompletedAt =
      body.status === undefined
        ? undefined
        : body.status === TaskStatus.COMPLETED
          ? existing.completedAt ?? new Date()
          : null;

    const updated = await prisma.task.update({
      where: { id: taskId },
      data: {
        ...(body.title !== undefined ? { title: body.title } : {}),
        ...(body.description !== undefined ? { description: body.description } : {}),
        ...(body.status !== undefined ? { status: body.status } : {}),
        ...(nextCompletedAt !== undefined ? { completedAt: nextCompletedAt } : {}),
        ...(body.priority !== undefined ? { priority: body.priority } : {}),
        ...(body.dueAt !== undefined ? { dueAt: body.dueAt ? new Date(body.dueAt) : null } : {}),
        ...(body.category !== undefined ? { category: body.category } : {}),
        ...(body.tags !== undefined ? { tags: body.tags } : {}),
        syncVersion: { increment: 1 },
      },
      include: taskInclude,
    });

    sendSuccess(res, updated);
  }
);

tasksRouter.delete(
  '/:id',
  validateRequest({ params: taskIdParamSchema }),
  async (req, res) => {
    const userId = req.auth!.userId;
    const taskId = req.params.id!;

    const existing = await prisma.task.findFirst({
      where: { id: taskId, userId, deletedAt: null },
    });
    if (!existing) {
      throw Errors.notFound('Task');
    }

    const now = new Date();
    await prisma.$transaction([
      prisma.task.update({
        where: { id: taskId },
        data: { deletedAt: now, syncVersion: { increment: 1 } },
      }),
      prisma.subtask.updateMany({
        where: { taskId, userId, deletedAt: null },
        data: { deletedAt: now, syncVersion: { increment: 1 } },
      }),
      prisma.reminder.updateMany({
        where: { taskId, userId, deletedAt: null },
        data: { deletedAt: now, syncVersion: { increment: 1 } },
      }),
    ]);

    sendSuccess(res, { id: taskId, deleted: true });
  }
);

tasksRouter.post(
  '/:id/subtasks',
  validateRequest({ params: taskIdParamSchema, body: createSubtaskSchema }),
  async (req, res) => {
    const userId = req.auth!.userId;
    const taskId = req.params.id!;

    const task = await prisma.task.findFirst({
      where: { id: taskId, userId, deletedAt: null },
    });
    if (!task) {
      throw Errors.notFound('Task');
    }

    const subtask = await prisma.subtask.create({
      data: {
        ...(req.body.id ? { id: req.body.id } : {}),
        userId,
        taskId,
        title: req.body.title,
        isCompleted: req.body.isCompleted,
        sortOrder: req.body.sortOrder,
      },
    });

    sendSuccess(res, subtask, 201);
  }
);

tasksRouter.patch(
  '/:id/subtasks/:subtaskId',
  validateRequest({ params: subtaskParamsSchema, body: updateSubtaskSchema }),
  async (req, res) => {
    const userId = req.auth!.userId;
    const { id: taskId, subtaskId } = req.params;

    const existing = await prisma.subtask.findFirst({
      where: { id: subtaskId, taskId, userId, deletedAt: null },
    });
    if (!existing) {
      throw Errors.notFound('Subtask');
    }

    const updated = await prisma.subtask.update({
      where: { id: subtaskId },
      data: {
        ...(req.body.title !== undefined ? { title: req.body.title } : {}),
        ...(req.body.isCompleted !== undefined ? { isCompleted: req.body.isCompleted } : {}),
        ...(req.body.sortOrder !== undefined ? { sortOrder: req.body.sortOrder } : {}),
        syncVersion: { increment: 1 },
      },
    });

    sendSuccess(res, updated);
  }
);

tasksRouter.delete(
  '/:id/subtasks/:subtaskId',
  validateRequest({ params: subtaskParamsSchema }),
  async (req, res) => {
    const userId = req.auth!.userId;
    const { id: taskId, subtaskId } = req.params;

    const existing = await prisma.subtask.findFirst({
      where: { id: subtaskId, taskId, userId, deletedAt: null },
    });
    if (!existing) {
      throw Errors.notFound('Subtask');
    }

    await prisma.subtask.update({
      where: { id: subtaskId },
      data: { deletedAt: new Date(), syncVersion: { increment: 1 } },
    });

    sendSuccess(res, { id: subtaskId, deleted: true });
  }
);
