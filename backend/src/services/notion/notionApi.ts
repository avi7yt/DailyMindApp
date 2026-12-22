import type { NotionDatabase, NotionPage } from './mapping.js';

const BASE = 'https://api.notion.com/v1';
/** Pinned so database and query shapes stay stable. */
export const NOTION_VERSION = '2022-06-28';
/** Upper bound on pages read per sync, to keep one sync short. */
const MAX_PAGES = 2000;

export class NotionApiError extends Error {
  constructor(
    public readonly status: number,
    public readonly code: string,
    message: string
  ) {
    super(message);
    this.name = 'NotionApiError';
  }

  /** The token no longer works (revoked, expired). */
  get isUnauthorized(): boolean {
    return this.status === 401;
  }

  /** The object is gone or no longer shared with the integration. */
  get isNotFound(): boolean {
    return this.status === 404 || this.code === 'object_not_found';
  }
}

/** Minimal Notion client. Read-only: DailyMind never writes to Notion. */
export class NotionApi {
  constructor(private readonly token: string) {}

  /** Databases the user shared with DailyMind when they connected. */
  async listDatabases(): Promise<NotionDatabase[]> {
    const results: NotionDatabase[] = [];
    let cursor: string | undefined;
    for (let i = 0; i < 5; i++) {
      const page = await this.request<{ results: NotionDatabase[]; has_more: boolean; next_cursor: string | null }>(
        'POST',
        '/search',
        {
          filter: { property: 'object', value: 'database' },
          page_size: 100,
          ...(cursor ? { start_cursor: cursor } : {}),
        }
      );
      results.push(...page.results.filter((db) => !db.archived && !db.in_trash));
      if (!page.has_more || !page.next_cursor) break;
      cursor = page.next_cursor;
    }
    return results;
  }

  getDatabase(databaseId: string): Promise<NotionDatabase> {
    return this.request('GET', `/databases/${encodeURIComponent(databaseId)}`);
  }

  /** Every page of the database whose `dateProperty` is set. */
  async queryDatedPages(databaseId: string, dateProperty: string): Promise<NotionPage[]> {
    const results: NotionPage[] = [];
    let cursor: string | undefined;
    do {
      const page = await this.request<{ results: NotionPage[]; has_more: boolean; next_cursor: string | null }>(
        'POST',
        `/databases/${encodeURIComponent(databaseId)}/query`,
        {
          filter: { property: dateProperty, date: { is_not_empty: true } },
          page_size: 100,
          ...(cursor ? { start_cursor: cursor } : {}),
        }
      );
      results.push(...page.results);
      cursor = page.has_more && page.next_cursor ? page.next_cursor : undefined;
    } while (cursor && results.length < MAX_PAGES);
    return results;
  }

  private async request<T>(method: string, path: string, body?: unknown, retried = false): Promise<T> {
    const res = await fetch(`${BASE}${path}`, {
      method,
      headers: {
        Authorization: `Bearer ${this.token}`,
        'Notion-Version': NOTION_VERSION,
        ...(body ? { 'Content-Type': 'application/json' } : {}),
      },
      body: body ? JSON.stringify(body) : undefined,
      signal: AbortSignal.timeout(20_000),
    });
    if (res.status === 429 && !retried) {
      // Notion allows about three requests a second; wait as asked, once.
      const wait = Math.min(Number(res.headers.get('retry-after') ?? '1'), 10) * 1000;
      await new Promise((resolve) => setTimeout(resolve, wait));
      return this.request(method, path, body, true);
    }
    const json = (await res.json().catch(() => ({}))) as { code?: string; message?: string };
    if (!res.ok) {
      throw new NotionApiError(res.status, json.code ?? 'unknown', json.message ?? `Notion returned ${res.status}`);
    }
    return json as T;
  }
}
