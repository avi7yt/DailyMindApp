/**
 * Pure rules for email forwarded to a user's DailyMind address: who may send, what is skipped
 * before any AI call, Gmail's setup code, and the signature on requests from the email worker.
 */
import { createHash, createHmac, randomBytes, timingSafeEqual } from 'node:crypto';

/** One forwarded email as the Cloudflare email worker posts it. */
export interface InboundEmail {
  /** The DailyMind address it was sent to (the envelope recipient). */
  to: string;
  /** The envelope sender (MAIL FROM). Gmail auto-forwarding uses the user's own address here. */
  envelopeFrom: string;
  /** The From header, e.g. "Priya Shah <priya@college.edu>". */
  from: string | null;
  subject: string | null;
  date: string | null;
  messageId: string | null;
  /** Plain text body, already cut short by the worker. */
  text: string;
  /** Selected headers, lower-case names. */
  headers: Record<string, string>;
}

const TOKEN_ALPHABET = 'abcdefghijkmnpqrstuvwxyz23456789'; // no 0/o, 1/l
const TOKEN_LENGTH = 12;

/** A random, unguessable local part for the forwarding address (about 60 bits). */
export function newToken(): string {
  const bytes = randomBytes(TOKEN_LENGTH);
  let token = '';
  for (let i = 0; i < TOKEN_LENGTH; i++) token += TOKEN_ALPHABET[bytes[i]! % TOKEN_ALPHABET.length];
  return token;
}

export function forwardingAddress(token: string, domain: string): string {
  return `${token}@${domain}`;
}

/** The token from "token@domain" (or "token+anything@domain"), if the domain is ours. */
export function tokenFromRecipient(recipient: string, domain: string): string | null {
  const address = bareAddress(recipient);
  if (!address) return null;
  const at = address.lastIndexOf('@');
  if (address.slice(at + 1) !== domain.toLowerCase()) return null;
  const local = address.slice(0, at).split('+')[0]!;
  return /^[a-z0-9]{8,32}$/.test(local) ? local : null;
}

/** "Name <A@B.com>" or "a@b.com" as a lower-case bare address. */
export function bareAddress(value: string | null | undefined): string | null {
  if (!value) return null;
  const match = value.match(/<([^<>\s]+@[^<>\s]+)>/) ?? value.match(/([^\s<>"]+@[^\s<>"]+)/);
  return match ? match[1]!.trim().toLowerCase() : null;
}

/**
 * The address a mailbox really belongs to: lower case, without a "+tag", and for Gmail
 * without dots. Gmail auto-forwarding sends from "user+caf_=…@gmail.com", which becomes
 * "user@gmail.com".
 */
export function canonicalAddress(value: string | null | undefined): string | null {
  const address = bareAddress(value);
  if (!address) return null;
  const at = address.lastIndexOf('@');
  let local = address.slice(0, at).split('+')[0]!;
  let domain = address.slice(at + 1);
  if (domain === 'googlemail.com') domain = 'gmail.com';
  if (domain === 'gmail.com') local = local.replace(/\./g, '');
  return `${local}@${domain}`;
}

const GMAIL_CONFIRMATION_SENDER = 'forwarding-noreply@google.com';

/** True when the receiving mail server recorded an SPF or DKIM pass for the sender's domain. */
export function isAuthenticated(email: InboundEmail): boolean {
  const domain = bareAddress(email.envelopeFrom)?.split('@')[1];
  if (!domain) return false;
  const results = [email.headers['authentication-results'], email.headers['arc-authentication-results']]
    .filter((v): v is string => Boolean(v))
    .join(';')
    .toLowerCase();
  const spfPass =
    /\bspf=pass\b/.test(results) || /^\s*pass\b/i.test(email.headers['received-spf'] ?? '');
  const dkimPass = new RegExp(`\\bdkim=pass\\b[^;]*header\\.(d|i)=@?([a-z0-9.-]*\\.)?${escapeRegex(domain)}\\b`).test(
    results,
  );
  return spfPass || dkimPass;
}

export type SenderCheck = 'owner' | 'gmail-confirmation' | 'unknown-sender' | 'unauthenticated';

/**
 * Who sent this, and may it be read? Only two senders are accepted, and only when the mail
 * server confirmed the sending domain (SPF or DKIM):
 * - the user's own account (manual forward, or Gmail auto-forward);
 * - Gmail's forwarding confirmation, so the app can show the setup code.
 */
export function checkSender(
  email: InboundEmail,
  accountEmail: string,
  options: { requireAuthentication: boolean },
): SenderCheck {
  const envelope = bareAddress(email.envelopeFrom);
  const isConfirmation = envelope === GMAIL_CONFIRMATION_SENDER;
  const isOwner = canonicalAddress(email.envelopeFrom) === canonicalAddress(accountEmail);
  if (!isConfirmation && !isOwner) return 'unknown-sender';
  if (options.requireAuthentication && !isAuthenticated(email)) return 'unauthenticated';
  return isConfirmation ? 'gmail-confirmation' : 'owner';
}

/** Older Gmail setup email: "(#123456789) Gmail Forwarding Confirmation - Receive Mail from x@gmail.com". */
export function gmailConfirmationCode(email: InboundEmail): string | null {
  const fromSubject = email.subject?.match(/\(#(\d{6,12})\)/);
  if (fromSubject) return fromSubject[1]!;
  const fromBody = email.text.match(/Confirmation code:\s*(\d{6,12})/i);
  return fromBody ? fromBody[1]! : null;
}

/**
 * Gmail's current setup email has no code, only a link: https://mail.google.com/mail/vf-...
 * Only that exact Google address is accepted, because the app opens it in the browser.
 */
export function gmailConfirmationLink(email: InboundEmail): string | null {
  const match = email.text.match(/https:\/\/mail\.google\.com\/mail\/vf-[A-Za-z0-9%_\-.~]+/);
  return match && match[0].length <= 1000 ? match[0] : null;
}

/** Words that keep a bulk-looking email in, because bills and notices often come from mailing systems. */
const ACTION_WORDS =
  /\b(due|deadline|overdue|payment|pay|bill|invoice|fee|fees|exam|interview|meeting|appointment|renew|renewal|expir\w*|submit|submission|verify|security|alert|reminder|booking|ticket|schedule\w*)\b/i;

const MACHINE_SENDERS = /^(mailer-daemon|postmaster)@/i;

export type FilterResult = { read: true } | { read: false; reason: string };

/**
 * Free filtering before any AI call. Drops automatic replies, bounces, mailing lists and
 * marketing; keeps bulk mail whose subject sounds like something to act on.
 */
export function prefilter(email: InboundEmail): FilterResult {
  const h = email.headers;
  const originalFrom = bareAddress(email.from) ?? '';
  if (MACHINE_SENDERS.test(originalFrom)) return { read: false, reason: 'bounce' };
  const autoSubmitted = (h['auto-submitted'] ?? '').toLowerCase();
  if (autoSubmitted && autoSubmitted !== 'no' && autoSubmitted !== 'auto-generated') {
    return { read: false, reason: 'auto-reply' };
  }
  if (h['x-autoreply'] || h['x-autorespond']) return { read: false, reason: 'auto-reply' };
  const precedence = (h['precedence'] ?? '').toLowerCase();
  if (precedence === 'junk') return { read: false, reason: 'junk' };
  const subject = email.subject ?? '';
  const looksActionable = ACTION_WORDS.test(subject);
  if (h['list-id'] && !looksActionable) return { read: false, reason: 'mailing-list' };
  if ((precedence === 'bulk' || precedence === 'list' || h['list-unsubscribe']) && !looksActionable) {
    return { read: false, reason: 'bulk' };
  }
  if (email.text.trim().length === 0 && subject.trim().length === 0) return { read: false, reason: 'empty' };
  return { read: true };
}

/** A short stable key for de-duplicating the same email forwarded twice. */
export function messageKey(email: InboundEmail): string {
  const basis = email.messageId?.trim() || `${email.from}|${email.subject}|${email.date}|${email.text.slice(0, 200)}`;
  return createHash('sha256').update(basis).digest('hex').slice(0, 40);
}

/** Opens the original in Gmail on the web/app by its Message-ID. */
export function gmailSearchLink(messageId: string | null, accountEmail: string): string | null {
  if (!messageId) return null;
  const id = messageId.replace(/^<|>$/g, '').trim();
  if (!id) return null;
  return `https://mail.google.com/mail/?authuser=${encodeURIComponent(accountEmail)}#search/rfc822msgid%3A${encodeURIComponent(id)}`;
}

/** The text DailyMind sends to the AI. */
export function emailText(email: InboundEmail, maxBodyChars: number): string {
  let body = email.text.replace(/\r\n?/g, '\n').trim();
  if (body.length > maxBodyChars) body = `${body.slice(0, maxBodyChars)}…`;
  return [
    email.from ? `From: ${email.from}` : null,
    `Subject: ${email.subject ?? '(no subject)'}`,
    email.date ? `Date: ${email.date}` : null,
    '',
    body,
  ]
    .filter((line): line is string => line !== null)
    .join('\n');
}

/** How far the worker's clock may be from ours before a request is refused. */
export const SIGNATURE_MAX_SKEW_MS = 5 * 60 * 1000;

export function sign(secret: string, timestamp: string, body: string): string {
  return createHmac('sha256', secret).update(`${timestamp}.${body}`).digest('hex');
}

/** Checks the HMAC the email worker puts on each request, and that it is recent. */
export function verifySignature(
  secret: string,
  timestamp: string | undefined,
  signature: string | undefined,
  body: string,
  now = Date.now(),
): boolean {
  if (!secret || !timestamp || !signature || !/^\d{10,13}$/.test(timestamp)) return false;
  const ms = timestamp.length === 10 ? Number(timestamp) * 1000 : Number(timestamp);
  if (Math.abs(now - ms) > SIGNATURE_MAX_SKEW_MS) return false;
  const expected = Buffer.from(sign(secret, timestamp, body), 'hex');
  const given = Buffer.from(signature, 'hex');
  return given.length === expected.length && timingSafeEqual(given, expected);
}

function escapeRegex(value: string): string {
  return value.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
}
