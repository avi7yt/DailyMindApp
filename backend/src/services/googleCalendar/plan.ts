import { isImportable, type GoogleEvent } from './mapping.js';

/** What the planner needs to know about each of our events. */
export interface LocalSyncState {
  id: string;
  googleEventId: string | null;
  googleUpdated: Date | null;
  googleSyncedAt: Date | null;
  updatedAt: Date;
  deletedAt: Date | null;
  fromGoogle: boolean;
  recurrenceRule: string | null;
  startsAt: Date;
  endsAt: Date;
}

export interface SyncPlan {
  /** New in Google: import. */
  pullCreate: GoogleEvent[];
  /** Changed in Google (and Google's change is newer): copy into ours. */
  pullUpdate: { localId: string; google: GoogleEvent }[];
  /** Deleted in Google: delete ours. */
  pullDelete: string[];
  /** Our event already exists in Google (an earlier insert whose result we never stored). */
  link: { localId: string; google: GoogleEvent }[];
  /** New in DailyMind: create in Google. */
  pushInsert: string[];
  /** Changed in DailyMind (and our change is newer): update Google. */
  pushPatch: string[];
  /** Deleted in DailyMind: delete in Google. */
  pushDelete: { localId: string; googleEventId: string }[];
}

export interface SyncWindow {
  from: Date;
  to: Date;
}

const DAY_MS = 24 * 60 * 60 * 1000;

const isDirty = (local: LocalSyncState) =>
  !local.googleSyncedAt || local.updatedAt.getTime() > local.googleSyncedAt.getTime();

/**
 * Two-way reconciliation between our events and Google's list for `window`.
 * When both sides changed the same event since the last sync, the later edit wins.
 */
export function planSync(locals: LocalSyncState[], googleEvents: GoogleEvent[], window: SyncWindow): SyncPlan {
  const plan: SyncPlan = {
    pullCreate: [],
    pullUpdate: [],
    pullDelete: [],
    link: [],
    pushInsert: [],
    pushPatch: [],
    pushDelete: [],
  };

  const byGoogleId = new Map<string, LocalSyncState>();
  const byId = new Map<string, LocalSyncState>();
  const ownRecurring = new Set<string>();
  for (const local of locals) {
    byId.set(local.id, local);
    if (local.googleEventId) {
      byGoogleId.set(local.googleEventId, local);
      if (!local.fromGoogle && local.recurrenceRule && !local.deletedAt) ownRecurring.add(local.googleEventId);
    }
  }

  const seen = new Set<string>(); // Google ids present in the list (recurring parents included)
  const handled = new Set<string>(); // local ids already given an action

  for (const google of googleEvents) {
    seen.add(google.id);
    if (google.recurringEventId) seen.add(google.recurringEventId);

    // Instances of a recurring event we created: the parent is our event, skip the copies.
    if (google.recurringEventId && ownRecurring.has(google.recurringEventId)) continue;

    const local = byGoogleId.get(google.id);
    if (!local) {
      const ourId = google.extendedProperties?.private?.dailymindId;
      const ours = ourId ? byId.get(ourId) : undefined;
      if (ours && !ours.googleEventId && !ours.deletedAt && google.status !== 'cancelled') {
        plan.link.push({ localId: ours.id, google });
        handled.add(ours.id);
      } else if (!ourId && isImportable(google)) {
        plan.pullCreate.push(google);
      }
      continue;
    }

    if (local.deletedAt) continue; // our delete is pushed below
    handled.add(local.id);

    if (!isImportable(google)) {
      plan.pullDelete.push(local.id);
      continue;
    }

    const googleUpdated = google.updated ? new Date(google.updated) : null;
    const googleChanged =
      !local.googleUpdated || (googleUpdated !== null && googleUpdated.getTime() > local.googleUpdated.getTime());
    const dirty = isDirty(local);

    if (googleChanged && (!dirty || (googleUpdated?.getTime() ?? 0) >= local.updatedAt.getTime())) {
      plan.pullUpdate.push({ localId: local.id, google });
    } else if (dirty) {
      plan.pushPatch.push(local.id);
    }
  }

  // A deleted-in-Google event is simply missing from the list. Only trust that inside the
  // window, with a day of margin for all-day and timezone edges.
  const safeFrom = window.from.getTime() + DAY_MS;
  const safeTo = window.to.getTime() - DAY_MS;

  for (const local of locals) {
    if (handled.has(local.id)) continue;

    if (local.deletedAt) {
      if (local.googleEventId) plan.pushDelete.push({ localId: local.id, googleEventId: local.googleEventId });
      continue;
    }

    if (!local.googleEventId) {
      if (!local.fromGoogle) plan.pushInsert.push(local.id);
      continue;
    }

    if (seen.has(local.googleEventId)) {
      if (isDirty(local)) plan.pushPatch.push(local.id);
      continue;
    }

    // Linked but not in Google's list.
    if (isDirty(local)) {
      plan.pushPatch.push(local.id); // a 404 there means it really was deleted
    } else if (local.startsAt.getTime() >= safeFrom && local.endsAt.getTime() <= safeTo) {
      plan.pullDelete.push(local.id);
    }
  }

  return plan;
}
