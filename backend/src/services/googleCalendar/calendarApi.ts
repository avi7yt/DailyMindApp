import type { GoogleEvent } from './mapping.js';

const BASE = 'https://www.googleapis.com/calendar/v3';

export class GoogleApiError extends Error {
  constructor(
    public readonly status: number,
    message: string
  ) {
    super(message);
    this.name = 'GoogleApiError';
  }

  /** The event no longer exists in Google. */
  get isGone(): boolean {
    return this.status === 404 || this.status === 410;
  }
}

/** Minimal Google Calendar v3 client. `getAccessToken` refreshes as needed. */
export class CalendarApi {
  constructor(
    private readonly getAccessToken: () => Promise<string>,
    private readonly calendarId = 'primary'
  ) {}

  /** Every event (recurring ones expanded into instances) overlapping [timeMin, timeMax). */
  async listEvents(timeMin: Date, timeMax: Date): Promise<GoogleEvent[]> {
    const items: GoogleEvent[] = [];
    let pageToken: string | undefined;
    do {
      const params = new URLSearchParams({
        timeMin: timeMin.toISOString(),
        timeMax: timeMax.toISOString(),
        singleEvents: 'true',
        showDeleted: 'true',
        maxResults: '2500',
      });
      if (pageToken) params.set('pageToken', pageToken);
      const page = await this.request<{ items?: GoogleEvent[]; nextPageToken?: string }>(
        'GET',
        `${this.eventsPath()}?${params}`
      );
      items.push(...(page.items ?? []));
      pageToken = page.nextPageToken;
    } while (pageToken);
    return items;
  }

  /** The primary calendar; its `id` is the account's email address. */
  getPrimaryCalendar(): Promise<{ id: string; timeZone?: string }> {
    return this.request('GET', `${BASE}/calendars/primary`);
  }

  insertEvent(body: Record<string, unknown>): Promise<GoogleEvent> {
    return this.request('POST', this.eventsPath(), body);
  }

  patchEvent(googleEventId: string, body: Record<string, unknown>): Promise<GoogleEvent> {
    return this.request('PATCH', `${this.eventsPath()}/${encodeURIComponent(googleEventId)}`, body);
  }

  async deleteEvent(googleEventId: string): Promise<void> {
    try {
      await this.request('DELETE', `${this.eventsPath()}/${encodeURIComponent(googleEventId)}`);
    } catch (error) {
      if (error instanceof GoogleApiError && error.isGone) return; // already gone
      throw error;
    }
  }

  private eventsPath(): string {
    return `${BASE}/calendars/${encodeURIComponent(this.calendarId)}/events`;
  }

  private async request<T>(method: string, url: string, body?: unknown): Promise<T> {
    const token = await this.getAccessToken();
    const response = await fetch(url, {
      method,
      headers: {
        Authorization: `Bearer ${token}`,
        ...(body ? { 'Content-Type': 'application/json' } : {}),
      },
      body: body ? JSON.stringify(body) : undefined,
      signal: AbortSignal.timeout(20_000),
    });
    if (!response.ok) {
      const text = await response.text().catch(() => '');
      throw new GoogleApiError(response.status, `Google Calendar ${method} failed (${response.status}): ${text.slice(0, 300)}`);
    }
    if (response.status === 204) return undefined as T;
    const text = await response.text();
    return (text ? JSON.parse(text) : undefined) as T;
  }
}
