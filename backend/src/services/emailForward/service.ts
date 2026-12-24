import { prisma } from '../../config/database.js';
import { env } from '../../config/env.js';
import { logger } from '../../config/logger.js';
import { toExtractionRow } from '../../modules/inbox/inbox.routes.js';
import { isValidTimeZone } from '../../utils/timezone.js';
import { AiExtractionError, AiUnavailableError, isAiEnabled } from '../aiExtractor.js';
import { readEmail } from '../gmail/emailReader.js';
import { MAX_BODY_CHARS, senderName } from '../gmail/message.js';
import {
  checkSender,
  emailText,
  forwardingAddress,
  gmailConfirmationCode,
  gmailConfirmationLink,
  gmailSearchLink,
  messageKey,
  newToken,
  prefilter,
  tokenFromRecipient,
  type InboundEmail,
} from './rules.js';

/** At most this many forwarded emails per user per day reach the AI; the rest are dropped. */
export const DAILY_LIMIT = 200;
/** Inbox cards from forwarded mail that the user never acted on are deleted after this long. */
const UNUSED_RETENTION_MS = 30 * 24 * 60 * 60 * 1000;
/** De-duplication keys are kept this long. */
const SEEN_RETENTION_MS = 14 * 24 * 60 * 60 * 1000;

export function isEmailForwardAvailable(): boolean {
  return Boolean(env.INBOUND_EMAIL_DOMAIN && env.INBOUND_WEBHOOK_SECRET) && isAiEnabled();
}

export interface EmailForwardStatus {
  available: boolean;
  address: string | null;
  /** Gmail's setup code, shown while the user confirms forwarding in Gmail. */
  confirmationCode: string | null;
  /** Gmail's confirmation link; opening it while signed in to Gmail confirms forwarding. */
  confirmationUrl: string | null;
  confirmationReceivedAt: string | null;
  /** Gmail forwarding is set up: the user confirmed it, or mail from them has arrived. */
  confirmed: boolean;
  lastReceivedAt: string | null;
  dailyLimit: number;
}

export async function getStatus(userId: string): Promise<EmailForwardStatus> {
  const row = await prisma.emailForwardAddress.findUnique({ where: { userId } });
  return toStatus(row);
}

/** Creates the user's address, or returns the existing one. */
export async function enable(userId: string): Promise<EmailForwardStatus> {
  const existing = await prisma.emailForwardAddress.findUnique({ where: { userId } });
  if (existing) return toStatus(existing);
  const row = await prisma.emailForwardAddress.create({ data: { userId, token: newToken() } });
  return toStatus(row);
}

/** Replaces the address; mail to the old one is refused from now on. */
export async function regenerate(userId: string): Promise<EmailForwardStatus> {
  const row = await prisma.emailForwardAddress.upsert({
    where: { userId },
    create: { userId, token: newToken() },
    update: {
      token: newToken(),
      confirmationCode: null,
      confirmationUrl: null,
      confirmationReceivedAt: null,
      confirmedAt: null,
      lastReceivedAt: null,
    },
  });
  return toStatus(row);
}

/** The user finished Gmail's confirmation; the app then shows forwarding as set up. */
export async function markConfirmed(userId: string): Promise<EmailForwardStatus> {
  await prisma.emailForwardAddress.updateMany({ where: { userId, confirmedAt: null }, data: { confirmedAt: new Date() } });
  return getStatus(userId);
}

export async function disable(userId: string): Promise<void> {
  await prisma.$transaction([
    prisma.emailForwardAddress.deleteMany({ where: { userId } }),
    prisma.emailForwardSeen.deleteMany({ where: { userId } }),
  ]);
}

export type InboundOutcome =
  | 'saved'
  | 'not-important'
  | 'confirmation-code'
  | 'duplicate'
  | 'filtered'
  | 'unknown-address'
  | 'rejected-sender'
  | 'daily-limit'
  | 'ai-unavailable';

/**
 * Handles one forwarded email. Nothing from it is stored except, for important mail, the
 * subject, sender name, AI summary and dated suggestions. The body is never saved.
 */
export async function receive(email: InboundEmail): Promise<InboundOutcome> {
  const token = tokenFromRecipient(email.to, env.INBOUND_EMAIL_DOMAIN);
  if (!token) return 'unknown-address';
  const address = await prisma.emailForwardAddress.findUnique({
    where: { token },
    include: { user: { select: { email: true, isActive: true } } },
  });
  if (!address || !address.user.isActive) return 'unknown-address';
  const { userId } = address;

  const sender = checkSender(email, address.user.email, {
    requireAuthentication: env.INBOUND_REQUIRE_AUTH,
  });
  if (sender === 'unknown-sender' || sender === 'unauthenticated') {
    logger.info({ userId, reason: sender }, 'Forwarded email refused');
    return 'rejected-sender';
  }

  if (sender === 'gmail-confirmation') {
    const code = gmailConfirmationCode(email);
    const url = gmailConfirmationLink(email);
    if (!code && !url) {
      logger.warn({ userId }, 'Gmail confirmation email had no code or link');
      return 'filtered';
    }
    await prisma.emailForwardAddress.update({
      where: { userId },
      data: { confirmationCode: code, confirmationUrl: url, confirmationReceivedAt: new Date() },
    });
    return 'confirmation-code';
  }

  if (!address.confirmedAt) {
    // Mail from the user's own account proves Gmail forwarding works.
    await prisma.emailForwardAddress.update({ where: { userId }, data: { confirmedAt: new Date() } });
  }

  const key = messageKey(email);
  const already = await prisma.emailForwardSeen.findUnique({
    where: { userId_messageKey: { userId, messageKey: key } },
  });
  if (already) return 'duplicate';

  const now = new Date();
  await markSeen(userId, key, now);

  const filter = prefilter(email);
  if (!filter.read) return 'filtered';

  if (!(await takeDailySlot(userId, now))) {
    logger.warn({ userId }, 'Forwarded email dropped: daily limit reached');
    return 'daily-limit';
  }

  const timezone = await userTimezone(userId);
  const text = emailText(email, MAX_BODY_CHARS);
  let outcome: InboundOutcome;
  try {
    const reading = await readEmail(text, timezone, now);
    if (reading.important) {
      await saveEmail(userId, email, reading, address.user.email, timezone);
      outcome = 'saved';
    } else {
      outcome = 'not-important';
    }
  } catch (error) {
    if (error instanceof AiUnavailableError || error instanceof AiExtractionError) {
      // Let a retry of the same email through later.
      await prisma.emailForwardSeen
        .delete({ where: { userId_messageKey: { userId, messageKey: key } } })
        .catch(() => undefined);
      logger.warn({ userId, reason: error.message }, 'Forwarded email not read: AI unavailable');
      return 'ai-unavailable';
    }
    throw error;
  }
  await cleanUp(userId, now);
  return outcome;
}

async function saveEmail(
  userId: string,
  email: InboundEmail,
  reading: Awaited<ReturnType<typeof readEmail>>,
  accountEmail: string,
  timezone: string,
): Promise<void> {
  const item = await prisma.inboxItem.create({
    data: {
      userId,
      sourceType: 'EMAIL_FORWARD',
      sourceLabel: (email.subject ?? '(no subject)').slice(0, 160),
      sender: senderName(email.from)?.slice(0, 120) ?? null,
      summary: reading.summary || null,
      externalUrl: gmailSearchLink(email.messageId, accountEmail),
      // The email body is deliberately not stored.
      rawContent: null,
      processingStatus: 'COMPLETED',
      processedAt: new Date(),
    },
  });
  if (reading.items.length > 0) {
    const rows = await Promise.all(reading.items.map((extracted) => toExtractionRow(extracted, userId, item.id, timezone)));
    await prisma.aIExtraction.createMany({ data: rows });
  }
  await prisma.emailForwardAddress.update({ where: { userId }, data: { lastReceivedAt: new Date() } });
}

async function markSeen(userId: string, key: string, now: Date): Promise<void> {
  await prisma.emailForwardSeen
    .create({ data: { userId, messageKey: key, seenAt: now } })
    .catch(() => undefined); // a parallel delivery of the same email already took it
}

/** Counts this email against today's cap; false when the cap is reached. */
async function takeDailySlot(userId: string, now: Date): Promise<boolean> {
  const today = now.toISOString().slice(0, 10);
  const updated = await prisma.$executeRaw`
    UPDATE "EmailForwardAddress"
    SET "dailyCount" = CASE WHEN "dailyCountDate" = ${today} THEN "dailyCount" + 1 ELSE 1 END,
        "dailyCountDate" = ${today},
        "updatedAt" = ${now}
    WHERE "userId" = ${userId}
      AND ("dailyCountDate" IS DISTINCT FROM ${today} OR "dailyCount" < ${DAILY_LIMIT})`;
  return updated > 0;
}

/** Drops forwarded-mail cards the user never acted on after 30 days, and old de-dup keys. */
async function cleanUp(userId: string, now: Date): Promise<void> {
  await prisma
    .$transaction([
      prisma.inboxItem.deleteMany({
        where: {
          userId,
          sourceType: 'EMAIL_FORWARD',
          submittedAt: { lt: new Date(now.getTime() - UNUSED_RETENTION_MS) },
          extractions: { none: { reviewStatus: 'APPROVED' } },
        },
      }),
      prisma.emailForwardSeen.deleteMany({
        where: { userId, seenAt: { lt: new Date(now.getTime() - SEEN_RETENTION_MS) } },
      }),
    ])
    .catch((error) => logger.warn({ err: error, userId }, 'Forwarded email clean-up failed'));
}

async function userTimezone(userId: string): Promise<string> {
  const tz = (await prisma.userProfile.findUnique({ where: { userId }, select: { timezone: true } }))?.timezone;
  return tz && isValidTimeZone(tz) ? tz : env.DEFAULT_TIMEZONE;
}

function toStatus(
  row: {
    token: string;
    confirmationCode: string | null;
    confirmationUrl: string | null;
    confirmationReceivedAt: Date | null;
    confirmedAt: Date | null;
    lastReceivedAt: Date | null;
  } | null,
): EmailForwardStatus {
  return {
    available: isEmailForwardAvailable(),
    address: row && env.INBOUND_EMAIL_DOMAIN ? forwardingAddress(row.token, env.INBOUND_EMAIL_DOMAIN) : null,
    confirmationCode: row?.confirmationCode ?? null,
    confirmationUrl: row?.confirmationUrl ?? null,
    confirmationReceivedAt: row?.confirmationReceivedAt?.toISOString() ?? null,
    confirmed: Boolean(row?.confirmedAt ?? row?.lastReceivedAt),
    lastReceivedAt: row?.lastReceivedAt?.toISOString() ?? null,
    dailyLimit: DAILY_LIMIT,
  };
}
