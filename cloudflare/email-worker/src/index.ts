/**
 * DailyMind email worker (Cloudflare Email Routing).
 *
 * Receives mail sent to <token>@<inbound domain>, keeps only what DailyMind needs (sender,
 * subject, date, Message-ID, plain text and a few headers used for checks), signs it and posts
 * it to the DailyMind API. Attachments are never read or sent, and nothing is stored here.
 */
import PostalMime from 'postal-mime';

export interface Env {
  API_URL: string;
  INBOUND_WEBHOOK_SECRET: string;
}

/** Only this much of a message is parsed: enough for the text, never large attachments. */
const MAX_PARSE_BYTES = 512 * 1024;
/** The API reads at most ~4,000 characters; send a little more for its own trimming. */
const MAX_TEXT_CHARS = 12_000;
const REQUEST_TIMEOUT_MS = 60_000;

/** Headers the API uses to check the sender and drop bulk mail. Everything else stays here. */
const KEPT_HEADERS = [
  'authentication-results',
  'arc-authentication-results',
  'received-spf',
  'list-unsubscribe',
  'list-id',
  'precedence',
  'auto-submitted',
  'x-autoreply',
  'x-autorespond',
];

export default {
  async email(message: ForwardableEmailMessage, env: Env): Promise<void> {
    const raw = await readCapped(message.raw, MAX_PARSE_BYTES);
    const parsed = await PostalMime.parse(raw);

    const headers: Record<string, string> = {};
    for (const name of KEPT_HEADERS) {
      const values = parsed.headers
        .filter((h) => h.key.toLowerCase() === name)
        .map((h) => h.value)
        .concat(message.headers.get(name) ?? []);
      const unique = [...new Set(values.filter(Boolean))];
      if (unique.length > 0) headers[name] = unique.join('; ').slice(0, 4000);
    }

    const text = (parsed.text?.trim() || htmlToText(parsed.html ?? '')).slice(0, MAX_TEXT_CHARS);
    const body = JSON.stringify({
      to: message.to,
      envelopeFrom: message.from,
      from: parsed.from ? formatAddress(parsed.from.name, parsed.from.address) : message.headers.get('from'),
      subject: parsed.subject ?? null,
      date: parsed.date ?? null,
      messageId: parsed.messageId ?? null,
      text,
      headers,
    });

    const timestamp = String(Date.now());
    const response = await fetch(env.API_URL, {
      method: 'POST',
      headers: {
        'content-type': 'application/json',
        'x-dailymind-timestamp': timestamp,
        'x-dailymind-signature': await sign(env.INBOUND_WEBHOOK_SECRET, `${timestamp}.${body}`),
      },
      body,
      signal: AbortSignal.timeout(REQUEST_TIMEOUT_MS),
    });

    if (response.status >= 500) {
      // Throwing makes delivery fail, so the sending server can retry later.
      throw new Error(`DailyMind API unavailable (${response.status})`);
    }
    if (!response.ok) {
      console.warn('DailyMind API refused the email', response.status);
      return;
    }
    const result = (await response.json().catch(() => null)) as { data?: { outcome?: string } } | null;
    // Outcome plus which sender-check headers arrived (names and pass/fail only, no addresses),
    // so a refused email can be explained from the Worker's logs.
    console.log('DailyMind outcome', result?.data?.outcome ?? 'unknown', {
      authHeaders: Object.keys(headers).filter((name) => name.includes('authentication') || name === 'received-spf'),
      spf: /\bspf=(\w+)/i.exec(headers['authentication-results'] ?? headers['arc-authentication-results'] ?? '')?.[1] ?? null,
      dkim: /\bdkim=(\w+)/i.exec(headers['authentication-results'] ?? headers['arc-authentication-results'] ?? '')?.[1] ?? null,
    });
    if (result?.data?.outcome === 'unknown-address') {
      // Tell the sender the address doesn't exist (e.g. it was regenerated or turned off).
      message.setReject('Unknown DailyMind address');
    }
    // Every other outcome (saved, filtered, refused sender…) is accepted silently, so strangers
    // learn nothing about the address.
  },
};

async function readCapped(stream: ReadableStream<Uint8Array>, maxBytes: number): Promise<Uint8Array> {
  const reader = stream.getReader();
  const chunks: Uint8Array[] = [];
  let size = 0;
  while (size < maxBytes) {
    const { done, value } = await reader.read();
    if (done || !value) break;
    const room = maxBytes - size;
    chunks.push(value.length > room ? value.subarray(0, room) : value);
    size += Math.min(value.length, room);
  }
  await reader.cancel().catch(() => undefined);
  const out = new Uint8Array(size);
  let offset = 0;
  for (const chunk of chunks) {
    out.set(chunk, offset);
    offset += chunk.length;
  }
  return out;
}

async function sign(secret: string, data: string): Promise<string> {
  const key = await crypto.subtle.importKey(
    'raw',
    new TextEncoder().encode(secret),
    { name: 'HMAC', hash: 'SHA-256' },
    false,
    ['sign'],
  );
  const mac = await crypto.subtle.sign('HMAC', key, new TextEncoder().encode(data));
  return [...new Uint8Array(mac)].map((b) => b.toString(16).padStart(2, '0')).join('');
}

function formatAddress(name: string | undefined, address: string | undefined): string | null {
  if (!address) return name ?? null;
  return name ? `${name} <${address}>` : address;
}

function htmlToText(html: string): string {
  return html
    .replace(/<(style|script|head)[\s\S]*?<\/\1>/gi, ' ')
    .replace(/<br\s*\/?>/gi, '\n')
    .replace(/<\/(p|div|tr|li|h[1-6])>/gi, '\n')
    .replace(/<[^>]+>/g, ' ')
    .replace(/&nbsp;/gi, ' ')
    .replace(/&amp;/gi, '&')
    .replace(/&lt;/gi, '<')
    .replace(/&gt;/gi, '>')
    .replace(/[ \t]+/g, ' ')
    .replace(/\n{3,}/g, '\n\n')
    .trim();
}
