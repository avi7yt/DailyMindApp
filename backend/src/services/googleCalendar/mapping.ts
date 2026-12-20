import { addDays, isValidTimeZone, localDateOf, zonedToUtc } from '../../utils/timezone.js';

/** The parts of a Google Calendar event resource we read or write. */
export interface GoogleEventTime {
  date?: string; // all-day: YYYY-MM-DD (end is exclusive)
  dateTime?: string; // timed: RFC 3339
  timeZone?: string;
}

export interface GoogleEvent {
  id: string;
  status?: 'confirmed' | 'tentative' | 'cancelled';
  summary?: string;
  description?: string;
  location?: string;
  start?: GoogleEventTime;
  end?: GoogleEventTime;
  updated?: string;
  recurringEventId?: string;
  recurrence?: string[];
  eventType?: string;
  extendedProperties?: { private?: Record<string, string> };
}

/** The fields of our Event that sync with Google. */
export interface SyncedEventFields {
  title: string;
  description: string | null;
  location: string | null;
  startsAt: Date;
  endsAt: Date;
  isAllDay: boolean;
  timezone: string;
}

/** Google event types that are not real appointments and would only clutter DailyMind. */
const IGNORED_EVENT_TYPES = new Set(['workingLocation']);

export function isImportable(event: GoogleEvent): boolean {
  if (event.status === 'cancelled') return false;
  if (event.eventType && IGNORED_EVENT_TYPES.has(event.eventType)) return false;
  return Boolean(event.start && event.end);
}

/** Google event -> our fields. Returns null when the times can't be read. */
export function fromGoogleEvent(event: GoogleEvent, fallbackTz: string): SyncedEventFields | null {
  const start = event.start;
  const end = event.end;
  if (!start || !end) return null;

  const tz = pickTz(start.timeZone ?? end.timeZone, fallbackTz);
  let startsAt: Date | null;
  let endsAt: Date | null;
  let isAllDay: boolean;

  if (start.date) {
    // All-day: midnight of the first day to midnight after the last day (end stays exclusive).
    isAllDay = true;
    startsAt = zonedToUtc(start.date, '00:00', tz);
    endsAt = zonedToUtc(end.date ?? addDays(start.date, 1), '00:00', tz);
  } else {
    isAllDay = false;
    startsAt = start.dateTime ? new Date(start.dateTime) : null;
    endsAt = end.dateTime ? new Date(end.dateTime) : null;
  }

  if (!startsAt || !endsAt || Number.isNaN(startsAt.getTime()) || Number.isNaN(endsAt.getTime())) {
    return null;
  }

  return {
    title: (event.summary ?? '').trim().slice(0, 240) || '(No title)',
    description: event.description?.slice(0, 4000) ?? null,
    location: event.location?.slice(0, 300) ?? null,
    startsAt,
    endsAt: endsAt < startsAt ? startsAt : endsAt,
    isAllDay,
    timezone: tz,
  };
}

export interface LocalEventForGoogle extends SyncedEventFields {
  id: string;
  recurrenceRule: string | null;
  fromGoogle: boolean;
}

/** Our event -> the body for a Google insert or patch. */
export function toGoogleEvent(event: LocalEventForGoogle): Record<string, unknown> {
  const tz = pickTz(event.timezone, 'UTC');
  const body: Record<string, unknown> = {
    summary: event.title,
    description: event.description ?? '',
    location: event.location ?? '',
  };

  if (event.isAllDay) {
    const startDate = localDateOf(event.startsAt, tz);
    let endDate = localDateOf(event.endsAt, tz);
    // DailyMind stores an all-day end either as the next midnight (exclusive, like Google)
    // or as a time on the last day. Only an exact midnight after the start is already exclusive.
    const endIsExclusiveMidnight =
      event.endsAt > event.startsAt && zonedToUtc(endDate, '00:00', tz)?.getTime() === event.endsAt.getTime();
    if (!endIsExclusiveMidnight) endDate = addDays(endDate, 1);
    if (endDate <= startDate) endDate = addDays(startDate, 1);
    body.start = { date: startDate };
    body.end = { date: endDate };
  } else {
    body.start = { dateTime: event.startsAt.toISOString(), timeZone: tz };
    body.end = { dateTime: event.endsAt.toISOString(), timeZone: tz };
  }

  // Recurrence only for our own events: imported Google instances must not get a rule.
  if (!event.fromGoogle) {
    body.recurrence = event.recurrenceRule ? [`RRULE:${event.recurrenceRule.replace(/^RRULE:/i, '')}`] : [];
    body.extendedProperties = { private: { dailymindId: event.id } };
  }
  return body;
}

function pickTz(candidate: string | undefined | null, fallback: string): string {
  return candidate && isValidTimeZone(candidate) ? candidate : fallback;
}
