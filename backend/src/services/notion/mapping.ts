import { zonedToUtc } from '../../utils/timezone.js';

/*
 * Pure mapping between Notion's API shapes (Notion-Version 2022-06-28) and DailyMind tasks.
 * Only the fields we read are typed.
 */

export interface RichText {
  plain_text?: string;
}

interface StatusOption {
  id: string;
  name: string;
}

export interface NotionPropertySchema {
  id: string;
  name?: string;
  type: string;
  status?: { options?: StatusOption[]; groups?: { name: string; option_ids?: string[] }[] };
  select?: { options?: StatusOption[] };
}

export interface NotionDatabase {
  id: string;
  title?: RichText[];
  url?: string;
  archived?: boolean;
  in_trash?: boolean;
  properties: Record<string, NotionPropertySchema>;
}

export interface NotionPageProperty {
  type: string;
  title?: RichText[];
  date?: { start: string; end?: string | null } | null;
  status?: { name: string } | null;
  select?: { name: string } | null;
  checkbox?: boolean;
}

export interface NotionPage {
  id: string;
  url?: string;
  last_edited_time: string;
  archived?: boolean;
  in_trash?: boolean;
  properties: Record<string, NotionPageProperty>;
}

export type TaskStatusValue = 'TODO' | 'IN_PROGRESS' | 'COMPLETED' | 'CANCELLED';
export type TaskPriorityValue = 'LOW' | 'MEDIUM' | 'HIGH' | 'URGENT';

/** Which properties of a database become which task fields. */
export interface ImportPlan {
  titleProperty: string;
  dateProperty: string;
  status?:
    | { property: string; kind: 'status' | 'select'; done: Set<string>; inProgress: Set<string>; cancelled: Set<string> }
    | { property: string; kind: 'checkbox' };
  priorityProperty?: string;
}

export interface DatabaseSummary {
  id: string;
  title: string;
  /** The date property used as the due date, or null when the database has none. */
  dateProperty: string | null;
  statusProperty: string | null;
  priorityProperty: string | null;
}

const DONE_NAME = /^(done|complete|completed|finished|closed|shipped|resolved)$/i;
const IN_PROGRESS_NAME = /^(in progress|doing|in review|started|ongoing|active)$/i;
const CANCELLED_NAME = /^(cancel+ed|won'?t do|dropped|abandoned)$/i;
const DUE_NAME = /due|deadline/i;
const CHECKBOX_DONE_NAME = /^(done|complete|completed|finished)$/i;

export function plainText(parts: RichText[] | undefined): string {
  return (parts ?? []).map((p) => p.plain_text ?? '').join('').trim();
}

function entries(db: NotionDatabase): [string, NotionPropertySchema][] {
  return Object.entries(db.properties ?? {});
}

/** Works out which properties to read. Returns null if the database has no title or no date. */
export function planImport(db: NotionDatabase): ImportPlan | null {
  const props = entries(db);
  const titleProperty = props.find(([, p]) => p.type === 'title')?.[0];
  const dates = props.filter(([, p]) => p.type === 'date').map(([name]) => name);
  const dateProperty = dates.find((name) => DUE_NAME.test(name)) ?? dates[0];
  if (!titleProperty || !dateProperty) return null;

  const plan: ImportPlan = { titleProperty, dateProperty };

  const statusProp = props.find(([, p]) => p.type === 'status');
  const statusSelect = props.find(([name, p]) => p.type === 'select' && /^status$/i.test(name));
  const doneCheckbox = props.find(([name, p]) => p.type === 'checkbox' && CHECKBOX_DONE_NAME.test(name));

  if (statusProp) {
    const [name, schema] = statusProp;
    const options = schema.status?.options ?? [];
    const groups = schema.status?.groups ?? [];
    const namesIn = (group: RegExp) => {
      const ids = new Set(groups.filter((g) => group.test(g.name)).flatMap((g) => g.option_ids ?? []));
      return options.filter((o) => ids.has(o.id)).map((o) => o.name);
    };
    // Notion's status groups are "To-do", "In progress" and "Complete"; fall back to option names.
    const done = new Set([...namesIn(/^complete/i), ...options.filter((o) => DONE_NAME.test(o.name)).map((o) => o.name)]);
    const inProgress = new Set([
      ...namesIn(/^in progress/i),
      ...options.filter((o) => IN_PROGRESS_NAME.test(o.name)).map((o) => o.name),
    ]);
    const cancelled = new Set(options.filter((o) => CANCELLED_NAME.test(o.name)).map((o) => o.name));
    plan.status = { property: name, kind: 'status', done, inProgress, cancelled };
  } else if (statusSelect) {
    const [name, schema] = statusSelect;
    const options = schema.select?.options ?? [];
    plan.status = {
      property: name,
      kind: 'select',
      done: new Set(options.filter((o) => DONE_NAME.test(o.name)).map((o) => o.name)),
      inProgress: new Set(options.filter((o) => IN_PROGRESS_NAME.test(o.name)).map((o) => o.name)),
      cancelled: new Set(options.filter((o) => CANCELLED_NAME.test(o.name)).map((o) => o.name)),
    };
  } else if (doneCheckbox) {
    plan.status = { property: doneCheckbox[0], kind: 'checkbox' };
  }

  const priority = props.find(([name, p]) => /priority/i.test(name) && (p.type === 'select' || p.type === 'status'));
  if (priority) plan.priorityProperty = priority[0];

  return plan;
}

export function summarizeDatabase(db: NotionDatabase): DatabaseSummary {
  const plan = planImport(db);
  return {
    id: db.id,
    title: plainText(db.title) || 'Untitled',
    dateProperty: plan?.dateProperty ?? null,
    statusProperty: plan?.status?.property ?? null,
    priorityProperty: plan?.priorityProperty ?? null,
  };
}

/** "P0" or "Urgent" → URGENT, and so on. Unknown names give undefined (keep the current value). */
export function priorityFrom(name: string | undefined | null): TaskPriorityValue | undefined {
  if (!name) return undefined;
  const n = name.trim().toLowerCase();
  if (/urgent|critical|highest|blocker|\bp0\b/.test(n)) return 'URGENT';
  if (/high|\bp1\b/.test(n)) return 'HIGH';
  if (/low|\bp3\b|\bp4\b/.test(n)) return 'LOW';
  if (/medium|normal|\bmed\b|\bp2\b/.test(n)) return 'MEDIUM';
  return undefined;
}

/**
 * A Notion date as a DailyMind due date. Date-only values become 23:59 in `tz`, the app's
 * convention for "due that day, no time". A range uses its end, which is the deadline.
 */
export function dueFrom(date: { start: string; end?: string | null } | null | undefined, tz: string): Date | null {
  const value = date?.end || date?.start;
  if (!value) return null;
  if (/^\d{4}-\d{2}-\d{2}$/.test(value)) return zonedToUtc(value, '23:59', tz);
  const parsed = new Date(value);
  return Number.isNaN(parsed.getTime()) ? null : parsed;
}

export interface ImportedTaskFields {
  title: string;
  dueAt: Date;
  status: TaskStatusValue;
  priority?: TaskPriorityValue;
}

/** The task a page becomes, or null if it can't be a task (no due date, or in the trash). */
export function taskFromPage(page: NotionPage, plan: ImportPlan, tz: string): ImportedTaskFields | null {
  if (page.archived || page.in_trash) return null;
  const dueAt = dueFrom(page.properties[plan.dateProperty]?.date, tz);
  if (!dueAt) return null;

  const title = plainText(page.properties[plan.titleProperty]?.title).slice(0, 500) || 'Untitled';

  let status: TaskStatusValue = 'TODO';
  if (plan.status?.kind === 'checkbox') {
    if (page.properties[plan.status.property]?.checkbox) status = 'COMPLETED';
  } else if (plan.status) {
    const prop = page.properties[plan.status.property];
    const name = (plan.status.kind === 'status' ? prop?.status?.name : prop?.select?.name) ?? '';
    if (plan.status.done.has(name)) status = 'COMPLETED';
    else if (plan.status.cancelled.has(name)) status = 'CANCELLED';
    else if (plan.status.inProgress.has(name)) status = 'IN_PROGRESS';
  }

  const priorityProp = plan.priorityProperty ? page.properties[plan.priorityProperty] : undefined;
  const priority = priorityFrom(priorityProp?.select?.name ?? priorityProp?.status?.name);

  return { title, dueAt, status, ...(priority ? { priority } : {}) };
}

const MINUTE = 60_000;

/**
 * Same defaults as the app (DefaultReminders.kt): date-only tasks at 09:00 that morning, timed
 * tasks an hour before. Null when that moment has passed or the task is finished.
 */
export function defaultReminderAt(dueAt: Date, status: TaskStatusValue, tz: string, now: Date): Date | null {
  if (status === 'COMPLETED' || status === 'CANCELLED') return null;
  const local = new Intl.DateTimeFormat('en-GB', { timeZone: tz, hour: '2-digit', minute: '2-digit', hourCycle: 'h23' })
    .format(dueAt);
  const dateOnly = local === '23:59';
  const at = new Date(dueAt.getTime() - (dateOnly ? (14 * 60 + 59) * MINUTE : 60 * MINUTE));
  return at > now ? at : null;
}

/** Who authorized the link: for a person, Notion includes their email if the integration may read it. */
export interface TokenOwner {
  type?: string;
  user?: { person?: { email?: string | null } | null } | null;
}

/** The authorizing person's email from Notion's token response, if it's there and looks valid. */
export function ownerEmailOf(tokens: { owner?: TokenOwner | null }): string | null {
  const email = tokens.owner?.user?.person?.email?.trim();
  return email && email.length <= 320 && /^[^\s@]+@[^\s@]+$/.test(email) ? email : null;
}
