import request from 'supertest';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { signAccessToken } from '../src/utils/jwt.js';

const { mockPrisma, askMock } = vi.hoisted(() => ({
  mockPrisma: {
    $disconnect: vi.fn(),
    deviceSession: { findUnique: vi.fn(), update: vi.fn() },
    userProfile: { findUnique: vi.fn() },
  },
  askMock: vi.fn(),
}));

vi.mock('../src/config/database.js', () => ({ prisma: mockPrisma }));
vi.mock('../src/services/aiExtractor.js', async (importOriginal) => ({
  ...(await importOriginal<typeof import('../src/services/aiExtractor.js')>()),
  isAiEnabled: () => true,
}));
vi.mock('../src/services/assistant/assistant.js', () => ({ askAssistant: askMock }));

import { createApp } from '../src/app.js';

const USER = '11111111-1111-4111-8111-111111111111';
const token = signAccessToken(USER, 'sess-a', 'a@example.com');
const app = createApp();
const ask = (body: unknown) =>
  request(app).post('/api/v1/assistant/ask').set('Authorization', `Bearer ${token}`).send(body as object);
const base64Of = (bytes: number) => Buffer.alloc(bytes, 1).toString('base64');

describe('POST /assistant/ask with a photo', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    mockPrisma.deviceSession.findUnique.mockResolvedValue({
      id: 'sess-a',
      userId: USER,
      revokedAt: null,
      expiresAt: new Date(Date.now() + 60_000),
      user: { isActive: true, email: 'a@example.com' },
    });
    mockPrisma.userProfile.findUnique.mockResolvedValue(null);
    askMock.mockResolvedValue({ reply: 'ok', actions: [] });
  });

  it('rejects a request with no message and no photo', async () => {
    expect((await ask({})).status).toBe(400);
  });

  it('rejects unsupported image types', async () => {
    expect((await ask({ image: { mimeType: 'image/gif', data: 'QUJD' } })).status).toBe(400);
  });

  it('rejects a photo over 2 MB', async () => {
    const res = await ask({ image: { mimeType: 'image/jpeg', data: base64Of(2 * 1024 * 1024 + 1) } });
    expect(res.status).toBe(400);
    expect(JSON.stringify(res.body)).toContain('Photo is too large');
  });

  it('accepts a photo with no message and passes it on', async () => {
    const res = await ask({ image: { mimeType: 'image/jpeg', data: 'QUJD' } });
    expect(res.status).toBe(200);
    expect(askMock).toHaveBeenCalledWith(
      expect.objectContaining({ message: '', image: { mimeType: 'image/jpeg', data: 'QUJD' } }),
    );
  });

  it('accepts a body over 1 MB on this route', async () => {
    const res = await ask({ message: 'what is this', image: { mimeType: 'image/jpeg', data: base64Of(1_500_000) } });
    expect(res.status).toBe(200);
  });

  it('keeps the 1 MB limit on other routes', async () => {
    const res = await request(app)
      .post('/api/v1/tasks')
      .set('Authorization', `Bearer ${token}`)
      .send({ title: 'x', description: 'a'.repeat(1_500_000) });
    expect(res.status).toBe(413);
  });
});
