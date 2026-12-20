import { describe, expect, it } from 'vitest';
import { describeNow, isValidTimeZone, zonedToUtc } from '../src/utils/timezone.js';

describe('timezone helpers', () => {
  it('converts Asia/Kolkata wall-clock time to UTC', () => {
    expect(zonedToUtc('2026-12-21', '09:30', 'Asia/Kolkata')?.toISOString()).toBe('2026-12-21T04:00:00.000Z');
  });

  it('handles DST zones on both sides of the switch', () => {
    expect(zonedToUtc('2026-01-15', '12:00', 'America/New_York')?.toISOString()).toBe('2026-01-15T17:00:00.000Z');
    expect(zonedToUtc('2026-07-15', '12:00', 'America/New_York')?.toISOString()).toBe('2026-07-15T16:00:00.000Z');
  });

  it('rejects malformed input', () => {
    expect(zonedToUtc('2026-13-01', '09:00', 'UTC')).toBeNull();
    expect(zonedToUtc('tomorrow', '09:00', 'UTC')).toBeNull();
    expect(zonedToUtc('2026-01-01', '9am', 'UTC')).toBeNull();
  });

  it('validates timezones and describes now', () => {
    expect(isValidTimeZone('Asia/Kolkata')).toBe(true);
    expect(isValidTimeZone('Mars/Base')).toBe(false);
    expect(describeNow(new Date('2026-12-20T13:30:00Z'), 'Asia/Kolkata')).toBe('Sunday, 2026-12-20 19:00');
  });
});
