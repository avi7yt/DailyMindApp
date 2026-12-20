import request from 'supertest';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { signAccessToken } from '../src/utils/jwt.js';

const { mockPrisma } = vi.hoisted(() => ({
  mockPrisma: {
    $disconnect: vi.fn(),
    $queryRaw: vi.fn(),
    $transaction: vi.fn(),
    deviceSession: {
      findUnique: vi.fn(),
      update: vi.fn(),
      updateMany: vi.fn(),
    },
    task: {
      findMany: vi.fn(),
      findFirst: vi.fn(),
      findUnique: vi.fn(),
      create: vi.fn(),
      update: vi.fn(),
    },
    event: {
      findMany: vi.fn(),
      findFirst: vi.fn(),
    },
    reminder: {
      findMany: vi.fn(),
      findUnique: vi.fn(),
      create: vi.fn(),
    },
    user: {
      deleteMany: vi.fn(),
    },
  },
}));

vi.mock('../src/config/database.js', () => ({
  prisma: mockPrisma,
  checkDatabaseHealth: vi.fn().mockResolvedValue(true),
}));

import { createApp } from '../src/app.js';

describe('Core REST API Auth, Validation & User Isolation', () => {
  const app = createApp();
  const userAToken = signAccessToken('11111111-1111-4111-8111-111111111111', 'sess-a', 'a@example.com');

  beforeEach(() => {
    vi.clearAllMocks();
    mockPrisma.deviceSession.findUnique.mockResolvedValue({
      id: 'sess-a',
      userId: '11111111-1111-4111-8111-111111111111',
      revokedAt: null,
      expiresAt: new Date(Date.now() + 60_000),
      user: { isActive: true, email: 'a@example.com' },
    });
  });

  it('rejects unauthenticated requests to protected routes with 401', async () => {
    const [tasksRes, eventsRes, remindersRes, usersRes] = await Promise.all([
      request(app).get('/api/v1/tasks'),
      request(app).get('/api/v1/events'),
      request(app).get('/api/v1/reminders'),
      request(app).get('/api/v1/users/me'),
    ]);

    expect(tasksRes.status).toBe(401);
    expect(eventsRes.status).toBe(401);
    expect(remindersRes.status).toBe(401);
    expect(usersRes.status).toBe(401);
  });

  it('validates task creation payload with Zod and returns 400 on invalid input', async () => {
    const res = await request(app)
      .post('/api/v1/tasks')
      .set('Authorization', `Bearer ${userAToken}`)
      .send({ title: '' });

    expect(res.status).toBe(400);
    expect(res.body.success).toBe(false);
    expect(res.body.error.code).toBe('VALIDATION_ERROR');
  });

  it('validates event end date >= start date and returns 400 when inverted', async () => {
    const res = await request(app)
      .post('/api/v1/events')
      .set('Authorization', `Bearer ${userAToken}`)
      .send({
        title: 'Viva Exam',
        startsAt: '2026-12-23T12:00:00.000Z',
        endsAt: '2026-12-23T10:00:00.000Z',
      });

    expect(res.status).toBe(400);
    expect(res.body.error.code).toBe('VALIDATION_ERROR');
  });

  it('enforces user isolation on GET /api/v1/tasks/:id by querying with authenticated userId', async () => {
    mockPrisma.task.findFirst.mockResolvedValue(null);

    const targetTaskId = '22222222-2222-4222-8222-222222222222';
    const res = await request(app)
      .get(`/api/v1/tasks/${targetTaskId}`)
      .set('Authorization', `Bearer ${userAToken}`);

    expect(res.status).toBe(404);
    expect(mockPrisma.task.findFirst).toHaveBeenCalledWith(
      expect.objectContaining({
        where: {
          id: targetTaskId,
          userId: '11111111-1111-4111-8111-111111111111',
          deletedAt: null,
        },
      })
    );
  });

  it('prevents attaching a reminder to another user task (404)', async () => {
    mockPrisma.task.findFirst.mockResolvedValue(null);

    const res = await request(app)
      .post('/api/v1/reminders')
      .set('Authorization', `Bearer ${userAToken}`)
      .send({
        targetType: 'TASK',
        taskId: '33333333-3333-4333-8333-333333333333',
        title: 'Check submission',
        remindAt: '2026-12-20T09:00:00.000Z',
      });

    expect(res.status).toBe(404);
    expect(mockPrisma.reminder.create).not.toHaveBeenCalled();
  });

  it('DELETE /users/me deletes only the authenticated user', async () => {
    mockPrisma.user.deleteMany.mockResolvedValue({ count: 1 });
    const res = await request(app)
      .delete('/api/v1/users/me')
      .set('Authorization', `Bearer ${userAToken}`);
    expect(res.status).toBe(200);
    expect(res.body.data).toEqual({ deleted: true });
    expect(mockPrisma.user.deleteMany).toHaveBeenCalledWith({
      where: { id: '11111111-1111-4111-8111-111111111111' },
    });
  });

  it('DELETE /users/me requires authentication', async () => {
    const res = await request(app).delete('/api/v1/users/me');
    expect(res.status).toBe(401);
    expect(mockPrisma.user.deleteMany).not.toHaveBeenCalled();
  });
});
