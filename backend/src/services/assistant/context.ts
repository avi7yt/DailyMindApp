import crypto from 'node:crypto';
import { z } from 'zod';
import { addDays, localDateOf, localTimeOf, zonedToUtc } from '../../utils/timezone.js';

/**
 * Pure helpers for the assistant: turning the user's items into prompt context with short
 * references (T1, E1), and turning the model's proposed actions back into concrete changes.
 */

export interface ContextTask {
  id: string;
  title: string;
  status: 'TODO' | 'IN_PROGRESS' | 'COMPLETED' | 'CANCELLED';
  priority: 'LOW' | 'MEDIUM' | 'HIGH' | 'URGENT';
  dueAt: Date | null;
  completedAt: Date | null;
}

export interface ContextEvent {
  id: string;
  title: string;
  location: string | null;
  startsAt: Date;
  endsAt: Date;
  isAllDay: boolean;
  status?: string;
  cancelReason?: string | null;
}

export type ItemRef =
  | { kind: 'task'; item: ContextTask }
  | { kind: 'event'; item: ContextEvent };

/** Date-only tasks are stored due at 23:59 local time; the app hides that time. */
const DATE_ONLY_TIME = '23:59';
const DAY_MS = 24 * 60 * 60 * 1000;

function day(instant: Date, tz: string): string {
  const weekday = new Intl.DateTimeFormat('en-US', { timeZone: tz, weekday: 'short' }).format(instant);
  return `${weekday} ${localDateOf(instant, tz)}`;
}

function oneLine(text: string, max = 120): string {
  return text.replace(/\s+/g, ' ').replace(/\|/g, '/').trim().slice(0, max);
}

export function buildContext(
  tasks: ContextTask[],
  events: ContextEvent[],
  tz: string
): { text: string; refs: Map<string, ItemRef> } {
  const refs = new Map<string, ItemRef>();
  const open = tasks.filter((t) => t.status === 'TODO' || t.status === 'IN_PROGRESS');
  const done = tasks.filter((t) => t.status === 'COMPLETED');

  const taskLine = (t: ContextTask, ref: string) => {
    const due = t.dueAt
      ? localTimeOf(t.dueAt, tz) === DATE_ONLY_TIME
        ? `due ${day(t.dueAt, tz)}`
        : `due ${day(t.dueAt, tz)} ${localTimeOf(t.dueAt, tz)}`
      : 'no due date';
    const extra = t.status === 'COMPLETED' && t.completedAt ? `completed ${day(t.completedAt, tz)}` : t.status;
    return `${ref} | ${oneLine(t.title)} | ${due} | ${t.priority} | ${extra}`;
  };

  const lines: string[] = ['Open tasks:'];
  let n = 0;
  for (const t of open) {
    const ref = `T${++n}`;
    refs.set(ref, { kind: 'task', item: t });
    lines.push(taskLine(t, ref));
  }
  if (open.length === 0) lines.push('(none)');

  lines.push('', 'Completed in the last 7 days:');
  for (const t of done) {
    const ref = `T${++n}`;
    refs.set(ref, { kind: 'task', item: t });
    lines.push(taskLine(t, ref));
  }
  if (done.length === 0) lines.push('(none)');

  lines.push('', 'Calendar events (last 7 days to next 30 days):');
  events.forEach((e, i) => {
    const ref = `E${i + 1}`;
    refs.set(ref, { kind: 'event', item: e });
    let when: string;
    if (e.isAllDay) {
      // All-day ends are exclusive midnights.
      const lastDay = new Date(Math.max(e.startsAt.getTime(), e.endsAt.getTime() - 1));
      const first = day(e.startsAt, tz);
      const last = day(lastDay, tz);
      when = first === last ? `${first} all day` : `${first} to ${last} all day`;
    } else {
      const sameDay = localDateOf(e.startsAt, tz) === localDateOf(e.endsAt, tz);
      when = sameDay
        ? `${day(e.startsAt, tz)} ${localTimeOf(e.startsAt, tz)}-${localTimeOf(e.endsAt, tz)}`
        : `${day(e.startsAt, tz)} ${localTimeOf(e.startsAt, tz)} to ${day(e.endsAt, tz)} ${localTimeOf(e.endsAt, tz)}`;
    }
    const state =
      e.status === 'CANCELLED'
        ? ` | CANCELLED${e.cancelReason ? ` (${oneLine(e.cancelReason, 80)})` : ''}`
        : e.status === 'COMPLETED'
          ? ' | done'
          : '';
    lines.push(`${ref} | ${oneLine(e.title)} | ${when}${e.location ? ` | at ${oneLine(e.location, 60)}` : ''}${state}`);
  });
  if (events.length === 0) lines.push('(none)');

  return { text: lines.join('\n'), refs };
}

// ---- The model's answer ----

export const ACTION_TYPES = ['CREATE_TASK', 'CREATE_EVENT', 'UPDATE_TASK', 'UPDATE_EVENT', 'COMPLETE_TASK'] as const;
const PRIORITIES = ['LOW', 'MEDIUM', 'HIGH', 'URGENT'] as const;

const nullableString = z.string().nullable().default(null);

export const assistantAnswerSchema = z.object({
  reply: z.string().default(''),
  actions: z
    .array(
      z.object({
        type: z.enum(ACTION_TYPES),
        targetRef: nullableString,
        title: nullableString,
        date: nullableString,
        startTime: nullableString,
        endDate: nullableString,
        endTime: nullableString,
        priority: z.enum(PRIORITIES).nullable().default(null),
        summary: z.string().default(''),
      })
    )
    .default([]),
});

export type AssistantAnswer = z.infer<typeof assistantAnswerSchema>;
type RawAction = AssistantAnswer['actions'][number];

const nullable = (type: string, description?: string) => ({ type, nullable: true, ...(description ? { description } : {}) });

export const geminiAssistantSchema = {
  type: 'OBJECT',
  properties: {
    reply: { type: 'STRING' },
    actions: {
      type: 'ARRAY',
      items: {
        type: 'OBJECT',
        properties: {
          type: { type: 'STRING', enum: [...ACTION_TYPES] },
          targetRef: nullable('STRING', 'T# or E# from my_items'),
          title: nullable('STRING'),
          date: nullable('STRING', 'YYYY-MM-DD'),
          startTime: nullable('STRING', 'HH:MM 24h'),
          endDate: nullable('STRING', 'YYYY-MM-DD'),
          endTime: nullable('STRING', 'HH:MM 24h'),
          priority: { type: 'STRING', nullable: true, enum: [...PRIORITIES] },
          summary: { type: 'STRING' },
        },
        required: ['type', 'targetRef', 'title', 'date', 'startTime', 'endDate', 'endTime', 'priority', 'summary'],
        propertyOrdering: ['type', 'targetRef', 'title', 'date', 'startTime', 'endDate', 'endTime', 'priority', 'summary'],
      },
    },
  },
  required: ['reply', 'actions'],
  propertyOrdering: ['reply', 'actions'],
};

/** A change the app shows as a card and applies only when the user taps Apply. */
export interface ProposedAction {
  id: string;
  type: (typeof ACTION_TYPES)[number];
  summary: string;
  targetId: string | null;
  targetTitle: string | null;
  title: string | null;
  priority: (typeof PRIORITIES)[number] | null;
  /** Tasks: new due time. Explicit null in an update means "leave as is" (field omitted). */
  dueAt?: string | null;
  startsAt?: string;
  endsAt?: string;
  isAllDay?: boolean;
}

/** Default cap on proposed changes per reply; a photo of a list may raise it. */
const MAX_ACTIONS = 5;
const DATE_RE = /^\d{4}-\d{2}-\d{2}$/;
const TIME_RE = /^([01]\d|2[0-3]):[0-5]\d$/;
const validDate = (v: string | null) => (v && DATE_RE.test(v) ? v : null);
const validTime = (v: string | null) => (v && TIME_RE.test(v) ? v : null);

/**
 * Checks each proposed action against the user's real items and turns dates into instants.
 * Anything malformed or pointing at an unknown item is dropped.
 */
export function resolveActions(
  raw: RawAction[],
  refs: Map<string, ItemRef>,
  tz: string,
  maxActions = MAX_ACTIONS,
): ProposedAction[] {
  const out: ProposedAction[] = [];
  for (const action of raw.slice(0, maxActions)) {
    const resolved = resolveOne(action, refs, tz);
    if (resolved) out.push(resolved);
  }
  return out;
}

function resolveOne(a: RawAction, refs: Map<string, ItemRef>, tz: string): ProposedAction | null {
  const date = validDate(a.date);
  const startTime = validTime(a.startTime);
  const endDate = validDate(a.endDate);
  const endTime = validTime(a.endTime);
  const title = a.title?.trim().slice(0, 240) || null;
  const target = a.targetRef ? refs.get(a.targetRef.trim().toUpperCase()) : undefined;
  const base = {
    id: crypto.randomUUID(),
    type: a.type,
    summary: a.summary.trim().slice(0, 200),
    targetId: null as string | null,
    targetTitle: null as string | null,
    title,
    priority: a.priority,
  };

  switch (a.type) {
    case 'CREATE_TASK': {
      if (!title) return null;
      const dueAt = date ? zonedToUtc(date, startTime ?? DATE_ONLY_TIME, tz) : null;
      return { ...base, summary: base.summary || `Add task “${title}”`, dueAt: dueAt?.toISOString() ?? null };
    }

    case 'CREATE_EVENT': {
      if (!title || !date) return null;
      const span = eventSpan(date, startTime, endDate, endTime, tz);
      if (!span) return null;
      return { ...base, summary: base.summary || `Add event “${title}”`, ...span };
    }

    case 'COMPLETE_TASK': {
      if (target?.kind !== 'task') return null;
      if (target.item.status === 'COMPLETED') return null;
      return {
        ...base,
        title: null,
        priority: null,
        targetId: target.item.id,
        targetTitle: target.item.title,
        summary: base.summary || `Mark “${target.item.title}” done`,
      };
    }

    case 'UPDATE_TASK': {
      if (target?.kind !== 'task') return null;
      const task = target.item;
      let dueAt: string | undefined;
      if (date || startTime) {
        const existingDate = task.dueAt ? localDateOf(task.dueAt, tz) : null;
        const newDate = date ?? existingDate;
        if (!newDate) return null; // a time alone needs a day
        // Moving to another day keeps the task's time (or its date-only marker).
        const keptTime = task.dueAt ? localTimeOf(task.dueAt, tz) : DATE_ONLY_TIME;
        dueAt = zonedToUtc(newDate, startTime ?? keptTime, tz)?.toISOString();
        if (!dueAt) return null;
      }
      const changes = dueAt !== undefined || (title && title !== task.title) || (a.priority && a.priority !== task.priority);
      if (!changes) return null;
      return {
        ...base,
        title: title && title !== task.title ? title : null,
        priority: a.priority && a.priority !== task.priority ? a.priority : null,
        targetId: task.id,
        targetTitle: task.title,
        summary: base.summary || `Update “${task.title}”`,
        ...(dueAt !== undefined ? { dueAt } : {}),
      };
    }

    case 'UPDATE_EVENT': {
      if (target?.kind !== 'event') return null;
      const event = target.item;
      let span: Pick<ProposedAction, 'startsAt' | 'endsAt' | 'isAllDay'> | null = null;
      if (date || startTime || endTime || endDate) {
        span = movedSpan(event, date, startTime, endDate, endTime, tz);
        if (!span) return null;
      }
      const renamed = title && title !== event.title ? title : null;
      if (!span && !renamed) return null;
      return {
        ...base,
        title: renamed,
        priority: null,
        targetId: event.id,
        targetTitle: event.title,
        summary: base.summary || `Update “${event.title}”`,
        ...(span ?? {}),
      };
    }
  }
}

function eventSpan(
  date: string,
  startTime: string | null,
  endDate: string | null,
  endTime: string | null,
  tz: string
): { startsAt: string; endsAt: string; isAllDay: boolean } | null {
  if (!startTime) {
    const start = zonedToUtc(date, '00:00', tz);
    const lastDay = endDate && endDate >= date ? endDate : date;
    const end = zonedToUtc(addDays(lastDay, 1), '00:00', tz); // exclusive, like Google
    return start && end ? { startsAt: start.toISOString(), endsAt: end.toISOString(), isAllDay: true } : null;
  }
  const start = zonedToUtc(date, startTime, tz);
  if (!start) return null;
  let end = endTime ? zonedToUtc(endDate ?? date, endTime, tz) : null;
  if (!end || end <= start) end = new Date(start.getTime() + 60 * 60 * 1000);
  return { startsAt: start.toISOString(), endsAt: end.toISOString(), isAllDay: false };
}

/** Moves an event, keeping its length unless a new end is given. */
function movedSpan(
  event: ContextEvent,
  date: string | null,
  startTime: string | null,
  endDate: string | null,
  endTime: string | null,
  tz: string
): Pick<ProposedAction, 'startsAt' | 'endsAt' | 'isAllDay'> | null {
  const duration = Math.max(0, event.endsAt.getTime() - event.startsAt.getTime());
  const newDate = date ?? localDateOf(event.startsAt, tz);

  if (event.isAllDay && !startTime) {
    const start = zonedToUtc(newDate, '00:00', tz);
    if (!start) return null;
    const days = Math.max(1, Math.round(duration / DAY_MS));
    const end = zonedToUtc(addDays(newDate, days), '00:00', tz);
    return end ? { startsAt: start.toISOString(), endsAt: end.toISOString(), isAllDay: true } : null;
  }

  const time = startTime ?? (event.isAllDay ? '09:00' : localTimeOf(event.startsAt, tz));
  const start = zonedToUtc(newDate, time, tz);
  if (!start) return null;
  let end: Date | null = endTime ? zonedToUtc(endDate ?? newDate, endTime, tz) : null;
  if (!end || end <= start) {
    end = new Date(start.getTime() + (event.isAllDay || duration === 0 ? 60 * 60 * 1000 : duration));
  }
  return { startsAt: start.toISOString(), endsAt: end.toISOString(), isAllDay: false };
}
