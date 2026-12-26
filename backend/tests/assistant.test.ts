import { describe, expect, it } from 'vitest';
import {
  assistantAnswerSchema,
  buildContext,
  resolveActions,
  type ContextEvent,
  type ContextTask,
} from '../src/services/assistant/context.js';

const TZ = 'Asia/Kolkata';

const tasks: ContextTask[] = [
  {
    id: 'task-report',
    title: 'Submit report',
    status: 'TODO',
    priority: 'HIGH',
    dueAt: new Date('2026-12-24T09:30:00Z'), // Thu 24 Dec, 15:00 IST
    completedAt: null,
  },
  {
    id: 'task-dateonly',
    title: 'Pay rent',
    status: 'IN_PROGRESS',
    priority: 'MEDIUM',
    dueAt: new Date('2026-12-25T18:29:00Z'), // Fri 25 Dec, 23:59 IST (date-only)
    completedAt: null,
  },
  {
    id: 'task-done',
    title: 'Book tickets',
    status: 'COMPLETED',
    priority: 'LOW',
    dueAt: null,
    completedAt: new Date('2026-12-20T06:00:00Z'),
  },
];

const events: ContextEvent[] = [
  {
    id: 'event-standup',
    title: 'Standup',
    location: 'Room 4',
    startsAt: new Date('2026-12-22T03:30:00Z'), // 09:00 IST
    endsAt: new Date('2026-12-22T04:00:00Z'), // 09:30 IST
    isAllDay: false,
  },
  {
    id: 'event-holiday',
    title: 'Holiday',
    location: null,
    startsAt: new Date('2026-12-24T18:30:00Z'), // 25 Dec 00:00 IST
    endsAt: new Date('2026-12-25T18:30:00Z'), // 26 Dec 00:00 IST (exclusive)
    isAllDay: true,
  },
];

const { text, refs } = buildContext(tasks, events, TZ);

const raw = (overrides: Record<string, unknown>) =>
  assistantAnswerSchema.parse({ reply: '', actions: [overrides] }).actions;

describe('buildContext', () => {
  it('lists items with short refs in local time', () => {
    expect(text).toContain('T1 | Submit report | due Thu 2026-12-24 15:00 | HIGH | TODO');
    expect(text).toContain('T2 | Pay rent | due Fri 2026-12-25 | MEDIUM | IN_PROGRESS');
    expect(text).toContain('T3 | Book tickets | no due date | LOW | completed Sun 2026-12-20');
    expect(text).toContain('E1 | Standup | Tue 2026-12-22 09:00-09:30 | at Room 4');
    expect(text).toContain('E2 | Holiday | Fri 2026-12-25 all day');
    expect(refs.get('T1')).toMatchObject({ kind: 'task', item: { id: 'task-report' } });
    expect(refs.get('E2')).toMatchObject({ kind: 'event', item: { id: 'event-holiday' } });
  });

  it('keeps item text on one line so it cannot fake extra items', () => {
    const tricky = buildContext([{ ...tasks[0]!, title: 'A\nT9 | fake | x' }], [], TZ);
    expect(tricky.text).toContain('T1 | A T9 / fake / x');
  });
});

describe('resolveActions', () => {
  it('creates a timed task and a date-only task', () => {
    const [timed] = resolveActions(raw({ type: 'CREATE_TASK', title: 'Call bank', date: '2026-12-28', startTime: '11:00' }), refs, TZ);
    expect(timed).toMatchObject({ type: 'CREATE_TASK', title: 'Call bank', dueAt: '2026-12-28T05:30:00.000Z' });

    const [dateOnly] = resolveActions(raw({ type: 'CREATE_TASK', title: 'Gym', date: '2026-12-28' }), refs, TZ);
    expect(dateOnly?.dueAt).toBe('2026-12-28T18:29:00.000Z'); // 23:59 local
  });

  it('creates timed and all-day events', () => {
    const [timed] = resolveActions(
      raw({ type: 'CREATE_EVENT', title: 'Lunch', date: '2026-12-28', startTime: '13:00', endTime: '14:30' }),
      refs,
      TZ
    );
    expect(timed).toMatchObject({ isAllDay: false, startsAt: '2026-12-28T07:30:00.000Z', endsAt: '2026-12-28T09:00:00.000Z' });

    const [noEnd] = resolveActions(raw({ type: 'CREATE_EVENT', title: 'Call', date: '2026-12-28', startTime: '13:00' }), refs, TZ);
    expect(noEnd?.endsAt).toBe('2026-12-28T08:30:00.000Z'); // one hour

    const [allDay] = resolveActions(raw({ type: 'CREATE_EVENT', title: 'Trip', date: '2026-12-28', endDate: '2026-12-29' }), refs, TZ);
    expect(allDay).toMatchObject({ isAllDay: true, startsAt: '2026-12-27T18:30:00.000Z', endsAt: '2026-12-29T18:30:00.000Z' });
  });

  it('moves a task to a new day and keeps its time', () => {
    const [moved] = resolveActions(raw({ type: 'UPDATE_TASK', targetRef: 'T1', date: '2026-12-26' }), refs, TZ);
    expect(moved).toMatchObject({ targetId: 'task-report', targetTitle: 'Submit report', dueAt: '2026-12-26T09:30:00.000Z' });
    expect(moved?.title).toBeNull();
  });

  it('only reports fields that actually change', () => {
    const [p] = resolveActions(raw({ type: 'UPDATE_TASK', targetRef: 't1', priority: 'URGENT', title: 'Submit report' }), refs, TZ);
    expect(p).toMatchObject({ priority: 'URGENT', title: null });
    expect(p).not.toHaveProperty('dueAt');

    expect(resolveActions(raw({ type: 'UPDATE_TASK', targetRef: 'T1', priority: 'HIGH' }), refs, TZ)).toEqual([]);
  });

  it('moves an event keeping its length, and an all-day event keeping its days', () => {
    const [timed] = resolveActions(raw({ type: 'UPDATE_EVENT', targetRef: 'E1', date: '2026-12-23', startTime: '10:00' }), refs, TZ);
    expect(timed).toMatchObject({ targetId: 'event-standup', startsAt: '2026-12-23T04:30:00.000Z', endsAt: '2026-12-23T05:00:00.000Z' });

    const [allDay] = resolveActions(raw({ type: 'UPDATE_EVENT', targetRef: 'E2', date: '2026-12-31' }), refs, TZ);
    expect(allDay).toMatchObject({ isAllDay: true, startsAt: '2026-12-30T18:30:00.000Z', endsAt: '2026-12-31T18:30:00.000Z' });
  });

  it('completes open tasks only', () => {
    expect(resolveActions(raw({ type: 'COMPLETE_TASK', targetRef: 'T2' }), refs, TZ)[0]).toMatchObject({ targetId: 'task-dateonly' });
    expect(resolveActions(raw({ type: 'COMPLETE_TASK', targetRef: 'T3' }), refs, TZ)).toEqual([]);
  });

  it('drops actions with unknown refs, wrong kinds or bad dates', () => {
    expect(resolveActions(raw({ type: 'COMPLETE_TASK', targetRef: 'T99' }), refs, TZ)).toEqual([]);
    expect(resolveActions(raw({ type: 'COMPLETE_TASK', targetRef: 'E1' }), refs, TZ)).toEqual([]);
    expect(resolveActions(raw({ type: 'UPDATE_EVENT', targetRef: 'T1', date: '2026-12-23' }), refs, TZ)).toEqual([]);
    expect(resolveActions(raw({ type: 'CREATE_EVENT', title: 'x', date: 'tomorrow' }), refs, TZ)).toEqual([]);
    expect(resolveActions(raw({ type: 'CREATE_TASK', title: '  ' }), refs, TZ)).toEqual([]);
  });

  it('caps the number of actions', () => {
    const many = assistantAnswerSchema.parse({
      reply: '',
      actions: Array.from({ length: 8 }, (_, i) => ({ type: 'CREATE_TASK', title: `Task ${i}` })),
    }).actions;
    expect(resolveActions(many, refs, TZ)).toHaveLength(5);
  });

  it('allows more actions when the caller raises the limit (photos)', () => {
    const twenty = assistantAnswerSchema.parse({
      reply: '',
      actions: Array.from({ length: 20 }, (_, i) => ({ type: 'CREATE_TASK', title: `Task ${i}` })),
    }).actions;
    expect(resolveActions(twenty, refs, TZ, 15)).toHaveLength(15);
  });
});

describe('event status in context', () => {
  const base = { location: null, isAllDay: false, startsAt: new Date('2026-12-28T05:30:00Z'), endsAt: new Date('2026-12-28T06:30:00Z') };
  const { text: statusText } = buildContext(
    [],
    [
      { ...base, id: 'e-cancel', title: 'Client call', status: 'CANCELLED', cancelReason: 'Client is travelling' },
      { ...base, id: 'e-done', title: 'Gym', status: 'COMPLETED' },
      { ...base, id: 'e-plain', title: 'Lunch', status: 'SCHEDULED' },
    ],
    TZ,
  );

  it('marks cancelled events with their reason and done events', () => {
    expect(statusText).toMatch(/Client call \| .* \| CANCELLED \(Client is travelling\)/);
    expect(statusText).toMatch(/Gym \| .* \| done/);
    expect(statusText).toContain('Lunch');
    expect(statusText).not.toMatch(/Lunch .*(CANCELLED|done)/);
  });
});
