import { z } from 'zod';
import { TaskPriority, TaskStatus } from '../../generated/prisma/enums.js';

export const taskIdParamSchema = z.object({
  id: z.uuid('Invalid task ID'),
});

export const subtaskParamsSchema = z.object({
  id: z.uuid('Invalid task ID'),
  subtaskId: z.uuid('Invalid subtask ID'),
});

export const listTasksQuerySchema = z.object({
  status: z.enum([TaskStatus.TODO, TaskStatus.IN_PROGRESS, TaskStatus.COMPLETED, TaskStatus.CANCELLED]).optional(),
  priority: z.enum([TaskPriority.LOW, TaskPriority.MEDIUM, TaskPriority.HIGH, TaskPriority.URGENT]).optional(),
  category: z.string().max(80).optional(),
  q: z.string().max(120).optional(),
  sortBy: z.enum(['dueAt', 'updatedAt', 'createdAt', 'priority']).default('dueAt'),
});

const subtaskInputSchema = z.object({
  id: z.uuid().optional(),
  title: z.string().trim().min(1, 'Subtask title is required').max(200),
  isCompleted: z.boolean().default(false),
  sortOrder: z.number().int().min(0).default(0),
});

const reminderInputSchema = z.object({
  id: z.uuid().optional(),
  title: z.string().trim().min(1).max(200).optional(),
  remindAt: z.iso.datetime('remindAt must be an ISO datetime'),
  minutesBefore: z.number().int().min(0).max(43200).optional(),
});

export const createTaskSchema = z.object({
  id: z.uuid().optional(),
  title: z.string().trim().min(1, 'Task title is required').max(240),
  description: z.string().max(4000).nullable().optional(),
  status: z.enum([TaskStatus.TODO, TaskStatus.IN_PROGRESS, TaskStatus.COMPLETED, TaskStatus.CANCELLED]).default(TaskStatus.TODO),
  priority: z.enum([TaskPriority.LOW, TaskPriority.MEDIUM, TaskPriority.HIGH, TaskPriority.URGENT]).default(TaskPriority.MEDIUM),
  dueAt: z.iso.datetime().nullable().optional(),
  category: z.string().trim().max(80).nullable().optional(),
  tags: z.array(z.string().trim().min(1).max(40)).max(20).default([]),
  subtasks: z.array(subtaskInputSchema).max(50).optional(),
  reminders: z.array(reminderInputSchema).max(10).optional(),
});

export const updateTaskSchema = z.object({
  title: z.string().trim().min(1).max(240).optional(),
  description: z.string().max(4000).nullable().optional(),
  status: z.enum([TaskStatus.TODO, TaskStatus.IN_PROGRESS, TaskStatus.COMPLETED, TaskStatus.CANCELLED]).optional(),
  priority: z.enum([TaskPriority.LOW, TaskPriority.MEDIUM, TaskPriority.HIGH, TaskPriority.URGENT]).optional(),
  dueAt: z.iso.datetime().nullable().optional(),
  category: z.string().trim().max(80).nullable().optional(),
  tags: z.array(z.string().trim().min(1).max(40)).max(20).optional(),
});

export const createSubtaskSchema = subtaskInputSchema;

export const updateSubtaskSchema = z.object({
  title: z.string().trim().min(1).max(200).optional(),
  isCompleted: z.boolean().optional(),
  sortOrder: z.number().int().min(0).optional(),
});
