import request from 'supertest';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { signAccessToken } from '../src/utils/jwt.js';

const USER = '11111111-1111-4111-8111-111111111111';
const ITEM = '22222222-2222-4222-8222-222222222222';

const { mockPrisma, mockAi } = vi.hoisted(() => ({
  mockPrisma: {
    $disconnect: vi.fn(),
    $queryRaw: vi.fn(),
    $transaction: vi.fn(async (ops: unknown[]) => Promise.all(ops)),
    deviceSession: { findUnique: vi.fn(), update: vi.fn(), updateMany: vi.fn() },
    userProfile: { findUnique: vi.fn() },
    inboxItem: {
      create: vi.fn(),
      update: vi.fn(),
      findFirst: vi.fn(),
      findMany: vi.fn(),
      findUniqueOrThrow: vi.fn(),
      deleteMany: vi.fn(),
    },
    aIExtraction: {
      createMany: vi.fn(),
      deleteMany: vi.fn(),
      findFirst: vi.fn(),
      update: vi.fn(),
      count: vi.fn(),
    },
    task: { findFirst: vi.fn() },
    event: { findFirst: vi.fn() },
  },
  mockAi: { enabled: true, extractItems: vi.fn() },
}));

vi.mock('../src/config/database.js', () => ({
  prisma: mockPrisma,
  checkDatabaseHealth: vi.fn().mockResolvedValue(true),
}));

vi.mock('../src/services/aiExtractor.js', async (importOriginal) => {
  const actual = await importOriginal<typeof import('../src/services/aiExtractor.js')>();
  return {
    ...actual,
    isAiEnabled: () => mockAi.enabled,
    extractItems: mockAi.extractItems,
  };
});

import { createApp } from '../src/app.js';
import { AiExtractionError } from '../src/services/aiExtractor.js';

describe('Inbox AI capture', () => {
  const app = createApp();
  const token = signAccessToken(USER, 'sess-a', 'a@example.com');
  const auth = { Authorization: `Bearer ${token}` };

  beforeEach(() => {
    vi.clearAllMocks();
    mockAi.enabled = true;
    mockPrisma.deviceSession.findUnique.mockResolvedValue({
      id: 'sess-a',
      userId: USER,
      revokedAt: null,
      expiresAt: new Date(Date.now() + 60_000),
      user: { isActive: true, email: 'a@example.com' },
    });
    mockPrisma.inboxItem.create.mockResolvedValue({ id: ITEM });
    mockPrisma.inboxItem.findUniqueOrThrow.mockResolvedValue({ id: ITEM, extractions: [] });
    mockPrisma.userProfile.findUnique.mockResolvedValue({ timezone: 'Asia/Kolkata' });
    mockPrisma.task.findFirst.mockResolvedValue(null);
    mockPrisma.event.findFirst.mockResolvedValue(null);
  });

  it('extracts suggestions and stores them with UTC times', async () => {
    mockAi.extractItems.mockResolvedValue([
      {
        kind: 'EVENT', title: 'Physics lab', description: 'Room 204', date: '2026-12-22', startTime: '10:00',
        endDate: null, endTime: null, priority: 'MEDIUM', confidence: 0.9, ambiguityReason: null,
      },
      {
        kind: 'DEADLINE', title: 'Submit fee form', description: null, date: '2026-12-24', startTime: null,
        endDate: null, endTime: null, priority: 'HIGH', confidence: 1.4, ambiguityReason: null,
      },
    ]);

    const res = await request(app).post('/api/v1/inbox').set(auth).send({ text: 'Physics lab Tue 10am, fee form by 24th' });

    expect(res.status).toBe(201);
    expect(mockAi.extractItems).toHaveBeenCalledWith('Physics lab Tue 10am, fee form by 24th', 'Asia/Kolkata');
    const rows = mockPrisma.aIExtraction.createMany.mock.calls[0][0].data;
    expect(rows[0]).toMatchObject({
      kind: 'EVENT',
      suggestedDate: new Date('2026-12-22T04:30:00.000Z'),
      suggestedEndDate: new Date('2026-12-22T05:30:00.000Z'), // defaults to one hour
      isAllDay: false,
      userId: USER,
    });
    expect(rows[1]).toMatchObject({
      kind: 'DEADLINE',
      suggestedDate: new Date('2026-12-24T18:29:00.000Z'), // end of the local day
      isAllDay: true,
      confidenceScore: 1, // clamped
    });
    expect(mockPrisma.inboxItem.update).toHaveBeenCalledWith(
      expect.objectContaining({ data: expect.objectContaining({ processingStatus: 'COMPLETED' }) })
    );
  });

  it('stores a friendly error when extraction fails', async () => {
    mockAi.extractItems.mockRejectedValue(new AiExtractionError('AI is busy right now. Try again in a minute.'));
    const res = await request(app).post('/api/v1/inbox').set(auth).send({ text: 'hello' });
    expect(res.status).toBe(201);
    expect(mockPrisma.inboxItem.update).toHaveBeenCalledWith({
      where: { id: ITEM },
      data: { processingStatus: 'FAILED', errorMessage: 'AI is busy right now. Try again in a minute.' },
    });
  });

  it('returns 503 when AI is not configured', async () => {
    mockAi.enabled = false;
    const res = await request(app).post('/api/v1/inbox').set(auth).send({ text: 'hello' });
    expect(res.status).toBe(503);
    expect(mockPrisma.inboxItem.create).not.toHaveBeenCalled();
  });

  it('validates input', async () => {
    const empty = await request(app).post('/api/v1/inbox').set(auth).send({ text: '   ' });
    const badTz = await request(app).post('/api/v1/inbox').set(auth).send({ text: 'x', timezone: 'Mars/Base' });
    expect(empty.status).toBe(400);
    expect(badTz.status).toBe(400);
  });

  it('only reviews suggestions that belong to the user', async () => {
    mockPrisma.aIExtraction.findFirst.mockResolvedValue(null);
    const res = await request(app)
      .patch(`/api/v1/inbox/extractions/${ITEM}`)
      .set(auth)
      .send({ reviewStatus: 'APPROVED' });
    expect(res.status).toBe(404);
    expect(mockPrisma.aIExtraction.findFirst).toHaveBeenCalledWith({ where: { id: ITEM, userId: USER } });
  });

  it('closes the inbox item when the last suggestion is reviewed', async () => {
    mockPrisma.aIExtraction.findFirst.mockResolvedValue({ id: ITEM, inboxItemId: 'item-1' });
    mockPrisma.aIExtraction.update.mockResolvedValue({ id: ITEM, reviewStatus: 'APPROVED' });
    mockPrisma.aIExtraction.count.mockResolvedValueOnce(0).mockResolvedValueOnce(1);
    const target = '33333333-3333-4333-8333-333333333333';
    const res = await request(app)
      .patch(`/api/v1/inbox/extractions/${ITEM}`)
      .set(auth)
      .send({ reviewStatus: 'APPROVED', approvedTargetId: target });
    expect(res.status).toBe(200);
    expect(mockPrisma.aIExtraction.update).toHaveBeenCalledWith({
      where: { id: ITEM },
      data: { reviewStatus: 'APPROVED', approvedTargetId: target },
    });
    expect(mockPrisma.inboxItem.update).toHaveBeenCalledWith({
      where: { id: 'item-1' },
      data: { reviewStatus: 'APPROVED' },
    });
  });
});
