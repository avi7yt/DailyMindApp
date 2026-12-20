import { describe, expect, it } from 'vitest';
import { fromGoogleEvent, toGoogleEvent, type GoogleEvent } from '../src/services/googleCalendar/mapping.js';
import { planSync, type LocalSyncState } from '../src/services/googleCalendar/plan.js';
import { openSecret, sealSecret } from '../src/utils/secretBox.js';

const TZ = 'Asia/Kolkata';
const window = { from: new Date('2026-11-21T00:00:00Z'), to: new Date('2027-06-19T00:00:00Z') };

function local(overrides: Partial<LocalSyncState> = {}): LocalSyncState {
  const synced = new Date('2026-12-20T10:00:00Z');
  return {
    id: 'local-1',
    googleEventId: 'g1',
    googleUpdated: new Date('2026-12-20T09:00:00Z'),
    googleSyncedAt: synced,
    updatedAt: synced,
    deletedAt: null,
    fromGoogle: false,
    recurrenceRule: null,
    startsAt: new Date('2026-12-24T09:00:00Z'),
    endsAt: new Date('2026-12-24T10:00:00Z'),
    ...overrides,
  };
}

function google(overrides: Partial<GoogleEvent> = {}): GoogleEvent {
  return {
    id: 'g1',
    status: 'confirmed',
    summary: 'Standup',
    start: { dateTime: '2026-12-24T09:00:00Z' },
    end: { dateTime: '2026-12-24T10:00:00Z' },
    updated: '2026-12-20T09:00:00Z',
    ...overrides,
  };
}

describe('Google event mapping', () => {
  it('reads a timed event', () => {
    const fields = fromGoogleEvent(
      google({ start: { dateTime: '2026-12-24T15:00:00+05:30', timeZone: TZ }, end: { dateTime: '2026-12-24T16:00:00+05:30' } }),
      'UTC'
    );
    expect(fields).toMatchObject({
      title: 'Standup',
      isAllDay: false,
      timezone: TZ,
      startsAt: new Date('2026-12-24T09:30:00Z'),
      endsAt: new Date('2026-12-24T10:30:00Z'),
    });
  });

  it('reads an all-day event as local midnights with an exclusive end', () => {
    const fields = fromGoogleEvent(google({ start: { date: '2026-12-25' }, end: { date: '2026-12-26' } }), TZ);
    expect(fields?.isAllDay).toBe(true);
    expect(fields?.startsAt.toISOString()).toBe('2026-12-24T18:30:00.000Z');
    expect(fields?.endsAt.toISOString()).toBe('2026-12-25T18:30:00.000Z');
  });

  it('gives untitled events a title', () => {
    expect(fromGoogleEvent(google({ summary: '  ' }), TZ)?.title).toBe('(No title)');
  });

  const base = {
    id: 'dm-1',
    title: 'Holiday',
    description: null,
    location: null,
    isAllDay: true,
    timezone: TZ,
    recurrenceRule: null,
    fromGoogle: false,
  };

  it('writes an all-day event stored with an exclusive midnight end', () => {
    const body = toGoogleEvent({
      ...base,
      startsAt: new Date('2026-12-24T18:30:00Z'), // 25 Dec 00:00 IST
      endsAt: new Date('2026-12-25T18:30:00Z'), // 26 Dec 00:00 IST
    });
    expect(body.start).toEqual({ date: '2026-12-25' });
    expect(body.end).toEqual({ date: '2026-12-26' });
  });

  it('writes an all-day event stored with an inclusive last day', () => {
    // The calendar screen stores a one-day all-day event with end == start.
    const body = toGoogleEvent({
      ...base,
      startsAt: new Date('2026-12-24T18:30:00Z'),
      endsAt: new Date('2026-12-24T18:30:00Z'),
    });
    expect(body.start).toEqual({ date: '2026-12-25' });
    expect(body.end).toEqual({ date: '2026-12-26' });
  });

  it('writes recurrence and our id only for DailyMind events', () => {
    const timed = {
      ...base,
      isAllDay: false,
      recurrenceRule: 'FREQ=WEEKLY',
      startsAt: new Date('2026-12-24T09:30:00Z'),
      endsAt: new Date('2026-12-24T10:30:00Z'),
    };
    const ours = toGoogleEvent(timed);
    expect(ours.recurrence).toEqual(['RRULE:FREQ=WEEKLY']);
    expect(ours.extendedProperties).toEqual({ private: { dailymindId: 'dm-1' } });
    expect(ours.start).toEqual({ dateTime: '2026-12-24T09:30:00.000Z', timeZone: TZ });

    const imported = toGoogleEvent({ ...timed, fromGoogle: true });
    expect(imported.recurrence).toBeUndefined();
    expect(imported.extendedProperties).toBeUndefined();
  });
});

describe('planSync', () => {
  it('imports new Google events and pushes new DailyMind events', () => {
    const plan = planSync(
      [local({ id: 'new-local', googleEventId: null, googleSyncedAt: null })],
      [google({ id: 'new-google' })],
      window
    );
    expect(plan.pullCreate.map((g) => g.id)).toEqual(['new-google']);
    expect(plan.pushInsert).toEqual(['new-local']);
  });

  it('does nothing when neither side changed', () => {
    const plan = planSync([local()], [google()], window);
    expect(Object.values(plan).every((list) => list.length === 0)).toBe(true);
  });

  it('pulls a Google edit', () => {
    const plan = planSync([local()], [google({ updated: '2026-12-21T08:00:00Z' })], window);
    expect(plan.pullUpdate.map((u) => u.localId)).toEqual(['local-1']);
    expect(plan.pushPatch).toEqual([]);
  });

  it('pushes a DailyMind edit', () => {
    const plan = planSync([local({ updatedAt: new Date('2026-12-21T08:00:00Z') })], [google()], window);
    expect(plan.pushPatch).toEqual(['local-1']);
    expect(plan.pullUpdate).toEqual([]);
  });

  it('lets the later edit win when both sides changed', () => {
    const editedHere = new Date('2026-12-21T08:00:00Z');
    const googleLater = planSync(
      [local({ updatedAt: editedHere })],
      [google({ updated: '2026-12-21T09:00:00Z' })],
      window
    );
    expect(googleLater.pullUpdate).toHaveLength(1);
    expect(googleLater.pushPatch).toEqual([]);

    const oursLater = planSync(
      [local({ updatedAt: editedHere })],
      [google({ updated: '2026-12-21T07:00:00Z' })],
      window
    );
    expect(oursLater.pushPatch).toEqual(['local-1']);
    expect(oursLater.pullUpdate).toEqual([]);
  });

  it('deletes ours when Google cancelled it, and Google’s when we deleted it', () => {
    expect(planSync([local()], [google({ status: 'cancelled' })], window).pullDelete).toEqual(['local-1']);

    const deletedHere = planSync([local({ deletedAt: new Date('2026-12-21T08:00:00Z') })], [google()], window);
    expect(deletedHere.pushDelete).toEqual([{ localId: 'local-1', googleEventId: 'g1' }]);
  });

  it('treats a linked event missing from the list as deleted, only inside the window', () => {
    expect(planSync([local()], [], window).pullDelete).toEqual(['local-1']);

    const nearEdge = local({ startsAt: window.from, endsAt: new Date(window.from.getTime() + 3600_000) });
    expect(planSync([nearEdge], [], window).pullDelete).toEqual([]);

    // Edited here but gone from the list: push, and let Google's 404 decide.
    const edited = local({ updatedAt: new Date('2026-12-21T08:00:00Z') });
    expect(planSync([edited], [], window).pushPatch).toEqual(['local-1']);
  });

  it('skips instances of our own recurring events and does not delete the parent', () => {
    const parent = local({ googleEventId: 'series', recurrenceRule: 'FREQ=DAILY' });
    const plan = planSync(
      [parent],
      [google({ id: 'series_20261224', recurringEventId: 'series' }), google({ id: 'series_20261225', recurringEventId: 'series' })],
      window
    );
    expect(plan.pullCreate).toEqual([]);
    expect(plan.pullDelete).toEqual([]);
  });

  it('links an event that reached Google but whose id we never stored', () => {
    const orphan = local({ id: 'dm-9', googleEventId: null, googleSyncedAt: null });
    const plan = planSync(
      [orphan],
      [google({ id: 'g-9', extendedProperties: { private: { dailymindId: 'dm-9' } } })],
      window
    );
    expect(plan.link.map((l) => [l.localId, l.google.id])).toEqual([['dm-9', 'g-9']]);
    expect(plan.pushInsert).toEqual([]);
    expect(plan.pullCreate).toEqual([]);
  });

  it('does not import working-location entries', () => {
    expect(planSync([], [google({ id: 'wl', eventType: 'workingLocation' })], window).pullCreate).toEqual([]);
  });
});

describe('secretBox', () => {
  const key = 'k'.repeat(40);

  it('round-trips and uses a fresh IV each time', () => {
    const a = sealSecret('refresh-token', key);
    const b = sealSecret('refresh-token', key);
    expect(a).not.toBe(b);
    expect(openSecret(a, key)).toBe('refresh-token');
  });

  it('rejects a wrong key or tampered data', () => {
    const sealed = sealSecret('refresh-token', key);
    expect(() => openSecret(sealed, 'x'.repeat(40))).toThrow();
    const parts = sealed.split('.');
    parts[3] = Buffer.from('tampered').toString('base64url');
    expect(() => openSecret(parts.join('.'), key)).toThrow();
  });

  it('refuses short keys', () => {
    expect(() => sealSecret('x', 'short')).toThrow(/32 characters/);
  });
});
