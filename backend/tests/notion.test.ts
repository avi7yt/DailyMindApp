import { describe, expect, it } from 'vitest';
import {
  defaultReminderAt,
  dueFrom,
  planImport,
  priorityFrom,
  summarizeDatabase,
  taskFromPage,
  type NotionDatabase,
  type NotionPage,
  ownerEmailOf,
} from '../src/services/notion/mapping.js';

const TZ = 'Asia/Kolkata';

function database(properties: NotionDatabase['properties']): NotionDatabase {
  return { id: 'db-1', title: [{ plain_text: 'Tasks' }], properties };
}

const statusSchema = {
  id: 's',
  type: 'status',
  status: {
    options: [
      { id: 'o1', name: 'Not started' },
      { id: 'o2', name: 'Working on it' },
      { id: 'o3', name: 'Shipped it' },
      { id: 'o4', name: 'Cancelled' },
    ],
    groups: [
      { name: 'To-do', option_ids: ['o1'] },
      { name: 'In progress', option_ids: ['o2'] },
      { name: 'Complete', option_ids: ['o3', 'o4'] },
    ],
  },
};

const taskDb = database({
  Name: { id: 't', type: 'title' },
  Created: { id: 'c', type: 'date' },
  'Due date': { id: 'd', type: 'date' },
  Status: statusSchema,
  Priority: { id: 'p', type: 'select' },
});

function page(properties: NotionPage['properties'], extra: Partial<NotionPage> = {}): NotionPage {
  return { id: 'page-1', url: 'https://www.notion.so/page-1', last_edited_time: '2026-12-20T10:00:00.000Z', properties, ...extra };
}

describe('planImport', () => {
  it('prefers a date property named like a due date', () => {
    const plan = planImport(taskDb)!;
    expect(plan.titleProperty).toBe('Name');
    expect(plan.dateProperty).toBe('Due date');
    expect(plan.priorityProperty).toBe('Priority');
  });

  it('reads done and in-progress from Notion status groups, whatever the option names', () => {
    const plan = planImport(taskDb)!;
    expect(plan.status?.kind).toBe('status');
    if (plan.status?.kind !== 'status') throw new Error('expected a status plan');
    expect([...plan.status.done]).toContain('Shipped it');
    expect([...plan.status.inProgress]).toEqual(['Working on it']);
    expect([...plan.status.cancelled]).toEqual(['Cancelled']);
  });

  it('falls back to a Done checkbox', () => {
    const plan = planImport(
      database({ Task: { id: 't', type: 'title' }, When: { id: 'w', type: 'date' }, Done: { id: 'x', type: 'checkbox' } })
    )!;
    expect(plan.status).toEqual({ property: 'Done', kind: 'checkbox' });
  });

  it('cannot import a database without a date', () => {
    const db = database({ Name: { id: 't', type: 'title' }, Tags: { id: 'g', type: 'multi_select' } });
    expect(planImport(db)).toBeNull();
    expect(summarizeDatabase(db)).toMatchObject({ title: 'Tasks', dateProperty: null });
  });
});

describe('dueFrom', () => {
  it('stores date-only values as 23:59 local, the app convention', () => {
    expect(dueFrom({ start: '2026-12-25' }, TZ)?.toISOString()).toBe('2026-12-25T18:29:00.000Z');
  });

  it('keeps exact times and uses the end of a range', () => {
    expect(dueFrom({ start: '2026-12-25T17:00:00.000+05:30' }, TZ)?.toISOString()).toBe('2026-12-25T11:30:00.000Z');
    expect(dueFrom({ start: '2026-12-20', end: '2026-12-24' }, TZ)?.toISOString()).toBe('2026-12-24T18:29:00.000Z');
  });

  it('returns null without a usable date', () => {
    expect(dueFrom(null, TZ)).toBeNull();
    expect(dueFrom({ start: 'soon' }, TZ)).toBeNull();
  });
});

describe('taskFromPage', () => {
  const plan = planImport(taskDb)!;

  it('maps title, due date, status and priority', () => {
    const task = taskFromPage(
      page({
        Name: { type: 'title', title: [{ plain_text: 'Send ' }, { plain_text: 'invoice' }] },
        'Due date': { type: 'date', date: { start: '2026-12-25' } },
        Status: { type: 'status', status: { name: 'Working on it' } },
        Priority: { type: 'select', select: { name: 'P0' } },
      }),
      plan,
      TZ
    );
    expect(task).toEqual({
      title: 'Send invoice',
      dueAt: new Date('2026-12-25T18:29:00.000Z'),
      status: 'IN_PROGRESS',
      priority: 'URGENT',
    });
  });

  it('marks pages in the Complete group as completed', () => {
    const task = taskFromPage(
      page({
        Name: { type: 'title', title: [] },
        'Due date': { type: 'date', date: { start: '2026-12-25' } },
        Status: { type: 'status', status: { name: 'Shipped it' } },
      }),
      plan,
      TZ
    );
    expect(task?.status).toBe('COMPLETED');
    expect(task?.title).toBe('Untitled');
  });

  it('skips pages without a due date and pages in the trash', () => {
    expect(taskFromPage(page({ Name: { type: 'title', title: [{ plain_text: 'x' }] } }), plan, TZ)).toBeNull();
    expect(
      taskFromPage(
        page({ 'Due date': { type: 'date', date: { start: '2026-12-25' } } }, { in_trash: true }),
        plan,
        TZ
      )
    ).toBeNull();
  });
});

describe('priorityFrom', () => {
  it('understands common naming schemes', () => {
    expect(priorityFrom('🔥 Urgent')).toBe('URGENT');
    expect(priorityFrom('High')).toBe('HIGH');
    expect(priorityFrom('P2')).toBe('MEDIUM');
    expect(priorityFrom('low')).toBe('LOW');
    expect(priorityFrom('Someday')).toBeUndefined();
  });
});

describe('defaultReminderAt', () => {
  const now = new Date('2026-12-20T00:00:00Z');

  it('reminds at 09:00 local on the day for date-only tasks', () => {
    const due = new Date('2026-12-25T18:29:00.000Z'); // 25 Dec 23:59 IST
    expect(defaultReminderAt(due, 'TODO', TZ, now)?.toISOString()).toBe('2026-12-25T03:30:00.000Z');
  });

  it('reminds an hour before timed tasks', () => {
    const due = new Date('2026-12-25T11:30:00.000Z');
    expect(defaultReminderAt(due, 'IN_PROGRESS', TZ, now)?.toISOString()).toBe('2026-12-25T10:30:00.000Z');
  });

  it('skips finished tasks and past moments', () => {
    const due = new Date('2026-12-25T11:30:00.000Z');
    expect(defaultReminderAt(due, 'COMPLETED', TZ, now)).toBeNull();
    expect(defaultReminderAt(due, 'TODO', TZ, new Date('2026-12-26T00:00:00Z'))).toBeNull();
  });
});

describe('ownerEmailOf', () => {
  it('reads the email of the person who connected Notion', () => {
    expect(ownerEmailOf({ owner: { type: 'user', user: { person: { email: ' sam@example.com ' } } } })).toBe(
      'sam@example.com'
    );
  });

  it('returns null when Notion shares no usable email', () => {
    expect(ownerEmailOf({})).toBeNull();
    expect(ownerEmailOf({ owner: { type: 'workspace' } })).toBeNull();
    expect(ownerEmailOf({ owner: { type: 'user', user: { person: { email: 'not an email' } } } })).toBeNull();
  });
});
