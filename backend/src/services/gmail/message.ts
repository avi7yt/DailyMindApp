/** Pure helpers that turn a Gmail API message into plain text for the AI. */

export interface GmailHeader {
  name: string;
  value: string;
}

export interface GmailPart {
  mimeType?: string;
  filename?: string;
  headers?: GmailHeader[];
  body?: { data?: string; size?: number };
  parts?: GmailPart[];
}

export interface GmailMessage {
  id: string;
  threadId?: string;
  labelIds?: string[];
  snippet?: string;
  internalDate?: string;
  payload?: GmailPart;
}

/** The longest email body sent to the AI. Longer mail is cut; deadlines are nearly always near the top. */
export const MAX_BODY_CHARS = 4000;

/** Mail that is never scanned: anything the user wrote, drafts, spam and bin. */
const SKIPPED_LABELS = new Set(['SENT', 'DRAFT', 'SPAM', 'TRASH', 'CHAT']);

export function shouldScan(message: GmailMessage): boolean {
  return !(message.labelIds ?? []).some((label) => SKIPPED_LABELS.has(label));
}

export function header(message: GmailMessage, name: string): string | null {
  const wanted = name.toLowerCase();
  const found = message.payload?.headers?.find((h) => h.name.toLowerCase() === wanted);
  return found?.value?.trim() || null;
}

export function decodeBase64Url(data: string): string {
  return Buffer.from(data.replace(/-/g, '+').replace(/_/g, '/'), 'base64').toString('utf8');
}

const ENTITIES: Record<string, string> = { amp: '&', lt: '<', gt: '>', quot: '"', apos: "'", nbsp: ' ' };

/** Rough HTML to text: drops style/script, keeps line breaks for blocks, decodes common entities. */
export function htmlToText(html: string): string {
  return html
    .replace(/<(style|script|head)[\s\S]*?<\/\1>/gi, ' ')
    .replace(/<br\s*\/?>/gi, '\n')
    .replace(/<\/(p|div|tr|li|h[1-6])>/gi, '\n')
    .replace(/<[^>]+>/g, ' ')
    .replace(/&(#\d+|#x[0-9a-f]+|[a-z]+);/gi, (match, code: string) => {
      if (code.startsWith('#x') || code.startsWith('#X')) return String.fromCodePoint(parseInt(code.slice(2), 16));
      if (code.startsWith('#')) return String.fromCodePoint(parseInt(code.slice(1), 10));
      return ENTITIES[code.toLowerCase()] ?? match;
    });
}

function findPart(part: GmailPart | undefined, mimeType: string): GmailPart | null {
  if (!part) return null;
  // Attachments carry a filename; their text is not part of the message.
  if (part.mimeType === mimeType && part.body?.data && !part.filename) return part;
  for (const child of part.parts ?? []) {
    const found = findPart(child, mimeType);
    if (found) return found;
  }
  return null;
}

/** The message body as plain text: the text part if there is one, else the HTML part, else the snippet. */
export function bodyText(message: GmailMessage): string {
  const plain = findPart(message.payload, 'text/plain');
  const html = plain ? null : findPart(message.payload, 'text/html');
  const raw = plain?.body?.data
    ? decodeBase64Url(plain.body.data)
    : html?.body?.data
      ? htmlToText(decodeBase64Url(html.body.data))
      : (message.snippet ?? '');
  return tidy(raw);
}

/** Collapses whitespace and drops quoted replies ("On Mon, X wrote:" and "> " lines). */
export function tidy(text: string): string {
  const lines = text.replace(/\r\n?/g, '\n').split('\n');
  const kept: string[] = [];
  for (const line of lines) {
    if (/^On .{4,200}wrote:\s*$/.test(line.trim())) break;
    if (line.trimStart().startsWith('>')) continue;
    kept.push(line.replace(/[ \t\u00a0]+/g, ' ').trim());
  }
  return kept.join('\n').replace(/\n{3,}/g, '\n\n').trim();
}

/** "Priya Shah <priya@x.com>" becomes "Priya Shah"; a bare address stays as it is. */
export function senderName(from: string | null): string | null {
  if (!from) return null;
  const match = from.match(/^\s*"?([^"<]+?)"?\s*<[^>]+>\s*$/);
  return (match?.[1] ?? from).trim() || null;
}

/** The text DailyMind keeps and sends to the AI: sender, subject, date and the start of the body. */
export function messageText(message: GmailMessage): { subject: string; text: string } {
  const subject = header(message, 'Subject') ?? '(no subject)';
  const from = header(message, 'From');
  const date = header(message, 'Date');
  let body = bodyText(message);
  if (body.length > MAX_BODY_CHARS) body = `${body.slice(0, MAX_BODY_CHARS)}…`;
  const lines = [
    from ? `From: ${from}` : null,
    `Subject: ${subject}`,
    date ? `Date: ${date}` : null,
    '',
    body,
  ].filter((line): line is string => line !== null);
  return { subject, text: lines.join('\n') };
}

/** Opens the email in Gmail (the app if installed, else the web), in the right account. */
export function gmailLink(messageId: string, email: string | null): string {
  const account = email ? `authuser=${encodeURIComponent(email)}` : 'authuser=0';
  return `https://mail.google.com/mail/?${account}#all/${encodeURIComponent(messageId)}`;
}
