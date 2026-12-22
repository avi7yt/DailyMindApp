import type { GmailMessage } from './message.js';

const BASE = 'https://gmail.googleapis.com/gmail/v1/users/me';

export class GmailApiError extends Error {
  constructor(
    readonly status: number,
    message: string,
  ) {
    super(message);
  }
}

/** The few read-only Gmail calls DailyMind makes. `token` returns a fresh access token. */
export class GmailApi {
  constructor(private readonly token: () => Promise<string>) {}

  private async get<T>(path: string, params: Record<string, string> = {}): Promise<T> {
    const url = new URL(`${BASE}${path}`);
    for (const [key, value] of Object.entries(params)) url.searchParams.set(key, value);
    const response = await fetch(url, {
      headers: { Authorization: `Bearer ${await this.token()}` },
      signal: AbortSignal.timeout(20_000),
    });
    if (!response.ok) {
      const body = (await response.json().catch(() => ({}))) as { error?: { message?: string } };
      throw new GmailApiError(response.status, body.error?.message ?? `Gmail request failed (${response.status})`);
    }
    return (await response.json()) as T;
  }

  async getProfile(): Promise<{ emailAddress: string }> {
    return this.get('/profile');
  }

  /** Ids of messages matching a Gmail search, newest first. */
  async listMessageIds(query: string, max: number): Promise<string[]> {
    const result = await this.get<{ messages?: { id: string }[] }>('/messages', {
      q: query,
      maxResults: String(max),
    });
    return (result.messages ?? []).map((m) => m.id);
  }

  async getMessage(id: string): Promise<GmailMessage> {
    return this.get(`/messages/${encodeURIComponent(id)}`, { format: 'full' });
  }
}
