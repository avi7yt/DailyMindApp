import request from 'supertest';
import { describe, expect, it, vi } from 'vitest';

vi.mock('../src/config/database.js', () => ({
  prisma: { $disconnect: vi.fn() },
  checkDatabaseHealth: vi.fn().mockResolvedValue(true),
}));

import { createApp } from '../src/app.js';
import { updateProfileSchema } from '../src/modules/users/users.schema.js';

describe('Request body errors', () => {
  const app = createApp();

  it('malformed JSON is a 400, not a 500', async () => {
    const res = await request(app)
      .post('/api/v1/auth/refresh')
      .set('content-type', 'application/json')
      .send('{"refreshToken": "broken');

    expect(res.status).toBe(400);
    expect(res.body.error.code).toBe('INVALID_REQUEST_BODY');
  });

  it('a body over the 1 MB limit is a 413, not a 500', async () => {
    const res = await request(app)
      .post('/api/v1/auth/refresh')
      .set('content-type', 'application/json')
      .send(JSON.stringify({ refreshToken: 'x'.repeat(1_100_000) }));

    expect(res.status).toBe(413);
    expect(res.body.error.code).toBe('PAYLOAD_TOO_LARGE');
  });
});

describe('Profile timezone validation', () => {
  it('accepts real IANA zones', () => {
    expect(updateProfileSchema.safeParse({ timezone: 'Asia/Kolkata' }).success).toBe(true);
    expect(updateProfileSchema.safeParse({ timezone: 'America/New_York' }).success).toBe(true);
  });

  it('rejects zones the server cannot use (they broke inbox capture)', () => {
    expect(updateProfileSchema.safeParse({ timezone: 'Asia/Kolkatta' }).success).toBe(false);
    expect(updateProfileSchema.safeParse({ timezone: 'Mars/Olympus' }).success).toBe(false);
  });
});
