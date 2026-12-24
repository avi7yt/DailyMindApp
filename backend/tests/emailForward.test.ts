import request from 'supertest';
import { beforeEach, describe, expect, it, vi } from 'vitest';

const SECRET = 'test-inbound-secret-0123456789-abcdef';
const DOMAIN = 'in.dailymind.test';

const { mockPrisma, readEmailMock } = vi.hoisted(() => {
  process.env.INBOUND_EMAIL_DOMAIN = 'in.dailymind.test';
  process.env.INBOUND_WEBHOOK_SECRET = 'test-inbound-secret-0123456789-abcdef';
  process.env.INBOUND_REQUIRE_AUTH = 'true';
  return {
    readEmailMock: vi.fn(),
    mockPrisma: {
      $disconnect: vi.fn(),
      $transaction: vi.fn().mockResolvedValue([]),
      $executeRaw: vi.fn(),
      emailForwardAddress: { findUnique: vi.fn(), update: vi.fn(), updateMany: vi.fn(), create: vi.fn() },
      emailForwardSeen: { findUnique: vi.fn(), create: vi.fn(), delete: vi.fn(), deleteMany: vi.fn() },
      inboxItem: { create: vi.fn(), deleteMany: vi.fn() },
      aIExtraction: { createMany: vi.fn() },
      userProfile: { findUnique: vi.fn() },
    },
  };
});

vi.mock('../src/config/database.js', () => ({
  prisma: mockPrisma,
  checkDatabaseHealth: vi.fn().mockResolvedValue(true),
}));
vi.mock('../src/services/gmail/emailReader.js', () => ({ readEmail: readEmailMock }));
vi.mock('../src/services/aiExtractor.js', async (importOriginal) => ({
  ...(await importOriginal<typeof import('../src/services/aiExtractor.js')>()),
  isAiEnabled: () => true,
}));

import { createApp } from '../src/app.js';
import {
  canonicalAddress,
  checkSender,
  gmailConfirmationCode,
  gmailConfirmationLink,
  isAuthenticated,
  messageKey,
  newToken,
  prefilter,
  sign,
  tokenFromRecipient,
  verifySignature,
  type InboundEmail,
} from '../src/services/emailForward/rules.js';
import { receive } from '../src/services/emailForward/service.js';

const OWNER = 'priya.shah@gmail.com';
const SPF_PASS = { 'authentication-results': 'mx.cloudflare.net; spf=pass smtp.mailfrom=gmail.com; dkim=pass header.d=gmail.com' };

function email(overrides: Partial<InboundEmail> = {}): InboundEmail {
  return {
    to: `abcd2345efgh@${DOMAIN}`,
    envelopeFrom: 'priyashah+caf_=abcd2345efgh=in.dailymind.test@gmail.com',
    from: 'Exam Cell <exams@college.edu>',
    subject: 'Physics exam on 5 Jan',
    date: 'Wed, 23 Dec 2026 10:00:00 +0530',
    messageId: '<abc123@college.edu>',
    text: 'Your physics exam is on 5 January at 10 AM.',
    headers: { ...SPF_PASS },
    ...overrides,
  };
}

describe('addresses', () => {
  it('makes long random tokens without look-alike characters', () => {
    const token = newToken();
    expect(token).toMatch(/^[a-km-np-z2-9]{12}$/);
    expect(newToken()).not.toBe(token);
  });

  it('reads the token only from our own domain', () => {
    expect(tokenFromRecipient(`abcd2345efgh@${DOMAIN}`, DOMAIN)).toBe('abcd2345efgh');
    expect(tokenFromRecipient(`"Me" <ABCD2345EFGH+x@${DOMAIN}>`, DOMAIN)).toBe('abcd2345efgh');
    expect(tokenFromRecipient('abcd2345efgh@evil.test', DOMAIN)).toBeNull();
    expect(tokenFromRecipient(`a@${DOMAIN}`, DOMAIN)).toBeNull();
  });

  it('treats Gmail dots, +tags and googlemail as the same mailbox', () => {
    expect(canonicalAddress('Priya.Shah+caf_=x=y@gmail.com')).toBe('priyashah@gmail.com');
    expect(canonicalAddress('priyashah@googlemail.com')).toBe('priyashah@gmail.com');
    expect(canonicalAddress('first.last@company.com')).toBe('first.last@company.com');
  });
});

describe('checkSender', () => {
  const opts = { requireAuthentication: true };

  it('accepts Gmail auto-forwarding from the account owner', () => {
    expect(checkSender(email(), OWNER, opts)).toBe('owner');
  });

  it('refuses anyone else, even with a valid SPF pass', () => {
    expect(checkSender(email({ envelopeFrom: 'stranger@gmail.com' }), OWNER, opts)).toBe('unknown-sender');
  });

  it('refuses the owner address when the mail server did not authenticate it', () => {
    expect(checkSender(email({ headers: {} }), OWNER, opts)).toBe('unauthenticated');
    expect(
      checkSender(email({ headers: { 'authentication-results': 'mx; spf=fail; dkim=pass header.d=evil.test' } }), OWNER, opts),
    ).toBe('unauthenticated');
  });

  it('recognises Gmail forwarding confirmation mail', () => {
    const confirmation = email({
      envelopeFrom: 'forwarding-noreply@google.com',
      headers: { 'authentication-results': 'mx; dkim=pass header.d=google.com' },
    });
    expect(checkSender(confirmation, OWNER, opts)).toBe('gmail-confirmation');
  });

  it('accepts a DKIM pass for the sender domain or a Received-SPF pass', () => {
    expect(isAuthenticated(email({ headers: { 'authentication-results': 'mx; dkim=pass header.d=gmail.com' } }))).toBe(true);
    expect(isAuthenticated(email({ headers: { 'received-spf': 'Pass (mx: domain of gmail.com)' } }))).toBe(true);
  });
});

describe('gmailConfirmationCode', () => {
  it('reads the code from the subject or the body', () => {
    expect(
      gmailConfirmationCode(email({ subject: '(#123456789) Gmail Forwarding Confirmation - Receive Mail from x@gmail.com' })),
    ).toBe('123456789');
    expect(gmailConfirmationCode(email({ subject: 'Gmail Forwarding', text: 'Confirmation code: 987654321' }))).toBe('987654321');
    expect(gmailConfirmationCode(email({ subject: 'Hello', text: 'no code' }))).toBeNull();
  });
});

describe('gmailConfirmationLink', () => {
  const body = 'To allow priya.shah@gmail.com to automatically forward mail to your address,\n' +
    'please click the link below to confirm the request:\n\nhttps://mail.google.com/mail/vf-%5BANGjdJ8fp-LaAiWq%5D-caHYTrxS4m_hO32DOaiNrZVZRxw\n\nIf you click the link';

  it('reads the link from the current Gmail confirmation email', () => {
    expect(gmailConfirmationLink(email({ text: body }))).toBe('https://mail.google.com/mail/vf-%5BANGjdJ8fp-LaAiWq%5D-caHYTrxS4m_hO32DOaiNrZVZRxw');
  });

  it('ignores links to any other address', () => {
    expect(gmailConfirmationLink(email({ text: 'https://evil.example/mail/vf-abc' }))).toBeNull();
    expect(gmailConfirmationLink(email({ text: 'https://mail.google.com.evil.example/mail/vf-abc' }))).toBeNull();
    expect(gmailConfirmationLink(email({ text: 'https://mail.google.com/mail/u/0/#inbox' }))).toBeNull();
  });
});

describe('prefilter', () => {
  it('reads ordinary mail', () => {
    expect(prefilter(email())).toEqual({ read: true });
  });

  it('drops marketing, mailing lists, auto-replies and bounces', () => {
    expect(prefilter(email({ subject: '50% off this weekend', headers: { 'list-unsubscribe': '<mailto:x>' } })).read).toBe(false);
    expect(prefilter(email({ subject: 'Weekly digest', headers: { 'list-id': '<news.example.com>' } })).read).toBe(false);
    expect(prefilter(email({ headers: { 'auto-submitted': 'auto-replied' } })).read).toBe(false);
    expect(prefilter(email({ from: 'MAILER-DAEMON@mx.example.com' })).read).toBe(false);
  });

  it('keeps bulk mail that looks like a bill or deadline', () => {
    expect(
      prefilter(email({ subject: 'Your electricity bill is due', headers: { 'list-unsubscribe': '<mailto:x>' } })).read,
    ).toBe(true);
  });
});

describe('messageKey', () => {
  it('is the same for the same Message-ID and differs otherwise', () => {
    expect(messageKey(email())).toBe(messageKey(email({ subject: 'changed' })));
    expect(messageKey(email())).not.toBe(messageKey(email({ messageId: '<other@x>' })));
  });
});

describe('verifySignature', () => {
  const now = 1_800_000_000_000;
  const ts = String(now);

  it('accepts a fresh, correct signature', () => {
    expect(verifySignature(SECRET, ts, sign(SECRET, ts, '{}'), '{}', now)).toBe(true);
  });

  it('refuses a wrong secret, a changed body or an old timestamp', () => {
    expect(verifySignature(SECRET, ts, sign('other-secret', ts, '{}'), '{}', now)).toBe(false);
    expect(verifySignature(SECRET, ts, sign(SECRET, ts, '{}'), '{"x":1}', now)).toBe(false);
    expect(verifySignature(SECRET, ts, sign(SECRET, ts, '{}'), '{}', now + 10 * 60 * 1000)).toBe(false);
    expect(verifySignature(SECRET, undefined, undefined, '{}', now)).toBe(false);
  });
});

describe('receive', () => {
  const address = {
    userId: 'user-1',
    token: 'abcd2345efgh',
    user: { email: OWNER, isActive: true },
  };

  beforeEach(() => {
    vi.clearAllMocks();
    mockPrisma.$transaction.mockResolvedValue([]);
    mockPrisma.emailForwardAddress.findUnique.mockResolvedValue(address);
    mockPrisma.emailForwardSeen.findUnique.mockResolvedValue(null);
    mockPrisma.emailForwardSeen.create.mockResolvedValue({});
    mockPrisma.$executeRaw.mockResolvedValue(1);
    mockPrisma.userProfile.findUnique.mockResolvedValue({ timezone: 'Asia/Kolkata' });
    mockPrisma.inboxItem.create.mockResolvedValue({ id: 'item-1' });
    readEmailMock.mockResolvedValue({ important: true, summary: 'Physics exam on 5 Jan at 10 AM.', items: [] });
  });

  it('marks forwarding confirmed when mail from the owner first arrives', async () => {
    await receive(email());
    expect(mockPrisma.emailForwardAddress.update).toHaveBeenCalledWith(
      expect.objectContaining({ data: { confirmedAt: expect.any(Date) } }),
    );

    vi.mocked(mockPrisma.emailForwardAddress.update).mockClear();
    mockPrisma.emailForwardAddress.findUnique.mockResolvedValue({ ...address, confirmedAt: new Date() });
    await receive(email({ messageId: '<other@mail.gmail.com>' }));
    const confirmedAgain = mockPrisma.emailForwardAddress.update.mock.calls.some(
      ([arg]: [{ data: Record<string, unknown> }]) => 'confirmedAt' in arg.data,
    );
    expect(confirmedAgain).toBe(false);
  });

  it('saves only the summary card for important mail, never the body', async () => {
    expect(await receive(email())).toBe('saved');
    const data = mockPrisma.inboxItem.create.mock.calls[0]![0].data;
    expect(data).toMatchObject({
      userId: 'user-1',
      sourceType: 'EMAIL_FORWARD',
      sourceLabel: 'Physics exam on 5 Jan',
      sender: 'Exam Cell',
      summary: 'Physics exam on 5 Jan at 10 AM.',
      rawContent: null,
    });
    expect(data.externalUrl).toContain('rfc822msgid');
  });

  it('stores nothing for mail the AI finds unimportant', async () => {
    readEmailMock.mockResolvedValue({ important: false, summary: '', items: [] });
    expect(await receive(email())).toBe('not-important');
    expect(mockPrisma.inboxItem.create).not.toHaveBeenCalled();
  });

  it('refuses strangers without calling the AI', async () => {
    expect(await receive(email({ envelopeFrom: 'stranger@gmail.com' }))).toBe('rejected-sender');
    expect(readEmailMock).not.toHaveBeenCalled();
  });

  it('refuses unknown addresses', async () => {
    mockPrisma.emailForwardAddress.findUnique.mockResolvedValue(null);
    expect(await receive(email())).toBe('unknown-address');
  });

  it('keeps the Gmail confirmation code for the setup screen', async () => {
    const result = await receive(
      email({
        envelopeFrom: 'forwarding-noreply@google.com',
        subject: '(#123456789) Gmail Forwarding Confirmation - Receive Mail from priya.shah@gmail.com',
        headers: { 'authentication-results': 'mx; dkim=pass header.d=google.com' },
      }),
    );
    expect(result).toBe('confirmation-code');
    expect(mockPrisma.emailForwardAddress.update.mock.calls[0]![0].data.confirmationCode).toBe('123456789');
    expect(readEmailMock).not.toHaveBeenCalled();
  });

  it('keeps the Gmail confirmation link when the email has no code', async () => {
    const result = await receive(
      email({
        envelopeFrom: 'forwarding-noreply@google.com',
        subject: '(Gmail Forwarding Confirmation - Receive Mail from priya.shah@gmail.com',
        text: 'please click the link below to confirm the request:\n\nhttps://mail.google.com/mail/vf-%5BANGjdJ8fp-LaAiWq%5D-caHYTrxS4m_hO32DOaiNrZVZRxw\n',
        headers: { 'authentication-results': 'mx; dkim=pass header.d=google.com' },
      }),
    );
    expect(result).toBe('confirmation-code');
    const data = mockPrisma.emailForwardAddress.update.mock.calls[0]![0].data;
    expect(data.confirmationUrl).toBe('https://mail.google.com/mail/vf-%5BANGjdJ8fp-LaAiWq%5D-caHYTrxS4m_hO32DOaiNrZVZRxw');
    expect(data.confirmationCode).toBeNull();
    expect(readEmailMock).not.toHaveBeenCalled();
  });

  it('filters marketing for free and skips duplicates', async () => {
    expect(await receive(email({ subject: 'Big sale', headers: { ...SPF_PASS, 'list-unsubscribe': '<x>' } }))).toBe('filtered');
    mockPrisma.emailForwardSeen.findUnique.mockResolvedValue({ id: 'seen' });
    expect(await receive(email())).toBe('duplicate');
    expect(readEmailMock).not.toHaveBeenCalled();
  });

  it('stops at the daily limit', async () => {
    mockPrisma.$executeRaw.mockResolvedValue(0);
    expect(await receive(email())).toBe('daily-limit');
    expect(readEmailMock).not.toHaveBeenCalled();
  });
});

describe('POST /inbound/email', () => {
  const app = createApp();
  const body = JSON.stringify(email());

  beforeEach(() => {
    vi.clearAllMocks();
    mockPrisma.emailForwardAddress.findUnique.mockResolvedValue(null);
  });

  it('refuses unsigned requests', async () => {
    const res = await request(app).post('/api/v1/inbound/email').set('content-type', 'application/json').send(body);
    expect(res.status).toBe(401);
    expect(mockPrisma.emailForwardAddress.findUnique).not.toHaveBeenCalled();
  });

  it('accepts a signed request and reports the outcome', async () => {
    const ts = String(Date.now());
    const res = await request(app)
      .post('/api/v1/inbound/email')
      .set('content-type', 'application/json')
      .set('x-dailymind-timestamp', ts)
      .set('x-dailymind-signature', sign(SECRET, ts, body))
      .send(body);
    expect(res.status).toBe(200);
    expect(res.body.data.outcome).toBe('unknown-address');
  });
});
