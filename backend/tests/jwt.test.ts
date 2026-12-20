import { describe, expect, it } from 'vitest';
import {
  hashToken,
  signAccessToken,
  signRefreshToken,
  verifyAccessToken,
  verifyRefreshToken,
} from '../src/utils/jwt.js';

describe('JWT & Token Hashing Utilities', () => {
  it('signs and verifies access tokens cleanly', () => {
    const token = signAccessToken('user-123', 'sess-456', 'student@college.edu');
    const decoded = verifyAccessToken(token);

    expect(decoded.sub).toBe('user-123');
    expect(decoded.sid).toBe('sess-456');
    expect(decoded.email).toBe('student@college.edu');
    expect(decoded.type).toBe('access');
  });

  it('rejects refresh tokens when verified as access tokens', () => {
    const refresh = signRefreshToken('user-123', 'sess-456');
    expect(() => verifyAccessToken(refresh)).toThrow();

    const decodedRefresh = verifyRefreshToken(refresh);
    expect(decodedRefresh.sub).toBe('user-123');
    expect(decodedRefresh.type).toBe('refresh');
  });

  it('hashes tokens deterministically with SHA-256 without returning plaintext', () => {
    const h1 = hashToken('sample-refresh-token');
    const h2 = hashToken('sample-refresh-token');
    expect(h1).toBe(h2);
    expect(h1).not.toBe('sample-refresh-token');
    expect(h1.length).toBe(64);
  });
});
