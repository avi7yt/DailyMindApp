import request from 'supertest';
import { describe, expect, it, vi } from 'vitest';

vi.mock('../src/config/database.js', () => ({
  prisma: { $disconnect: vi.fn() },
  checkDatabaseHealth: vi.fn().mockResolvedValue(true),
}));

import { createApp } from '../src/app.js';

describe('Backend Foundation Health & Routing', () => {
  const app = createApp();

  it('GET /api/v1/health returns healthy status', async () => {
    const res = await request(app).get('/api/v1/health');

    expect(res.status).toBe(200);
    expect(res.body.success).toBe(true);
    expect(res.body.data.service).toBe('dailymind-backend');
    expect(res.body.data.database).toBe('connected');
    expect(res.body.data.defaultTimezone).toBe('Asia/Kolkata');
  });

  it('GET /api/v1/unknown returns structured 404 error', async () => {
    const res = await request(app).get('/api/v1/unknown');

    expect(res.status).toBe(404);
    expect(res.body.success).toBe(false);
    expect(res.body.error.code).toBe('ROUTE_NOT_FOUND');
  });
});
