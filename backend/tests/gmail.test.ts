import { describe, expect, it } from 'vitest';
import {
  MAX_BODY_CHARS,
  bodyText,
  htmlToText,
  messageText,
  senderName,
  shouldScan,
  tidy,
  type GmailMessage,
} from '../src/services/gmail/message.js';

const b64 = (text: string) => Buffer.from(text, 'utf8').toString('base64url');

function message(overrides: Partial<GmailMessage> = {}, body?: GmailMessage['payload']): GmailMessage {
  return {
    id: 'm1',
    labelIds: ['INBOX'],
    snippet: 'snippet text',
    payload: body ?? {
      mimeType: 'multipart/alternative',
      headers: [
        { name: 'From', value: 'Priya Shah <priya@example.com>' },
        { name: 'Subject', value: 'Lab report due Friday' },
        { name: 'Date', value: 'Tue, 22 Dec 2026 10:00:00 +0530' },
      ],
      parts: [
        { mimeType: 'text/plain', body: { data: b64('Please submit the lab report by Friday 5 PM.') } },
        { mimeType: 'text/html', body: { data: b64('<p>ignored</p>') } },
      ],
    },
    ...overrides,
  };
}

describe('shouldScan', () => {
  it('scans inbox mail and skips what the user sent, drafts and spam', () => {
    expect(shouldScan(message())).toBe(true);
    expect(shouldScan(message({ labelIds: ['SENT'] }))).toBe(false);
    expect(shouldScan(message({ labelIds: ['DRAFT'] }))).toBe(false);
    expect(shouldScan(message({ labelIds: ['INBOX', 'SPAM'] }))).toBe(false);
  });
});

describe('bodyText', () => {
  it('prefers the plain-text part', () => {
    expect(bodyText(message())).toBe('Please submit the lab report by Friday 5 PM.');
  });

  it('falls back to HTML converted to text', () => {
    const html = message({}, {
      mimeType: 'text/html',
      body: { data: b64('<style>p{}</style><p>Fees due&nbsp;on <b>5 Jan</b></p><p>Thanks &amp; regards</p>') },
    });
    expect(bodyText(html)).toBe('Fees due on 5 Jan\nThanks & regards');
  });

  it('ignores attachments and uses the snippet when there is no body', () => {
    const onlyAttachment = message({}, {
      mimeType: 'multipart/mixed',
      parts: [{ mimeType: 'text/plain', filename: 'notes.txt', body: { data: b64('attachment text') } }],
    });
    expect(bodyText(onlyAttachment)).toBe('snippet text');
  });
});

describe('tidy', () => {
  it('drops quoted replies and extra blank lines', () => {
    const text = 'Meeting moved to 4 PM.\n\n\n\nOn Mon, 21 Dec 2026, Rahul wrote:\n> old message';
    expect(tidy(text)).toBe('Meeting moved to 4 PM.');
  });
});

describe('htmlToText', () => {
  it('decodes numeric entities', () => {
    expect(htmlToText('Rs&#8377; &#x2713;')).toBe('Rs₹ ✓');
  });
});

describe('senderName', () => {
  it('keeps the display name', () => {
    expect(senderName('"Priya Shah" <priya@example.com>')).toBe('Priya Shah');
    expect(senderName('priya@example.com')).toBe('priya@example.com');
    expect(senderName(null)).toBeNull();
  });
});

describe('messageText', () => {
  it('puts sender, subject and date above the body', () => {
    const { subject, text } = messageText(message());
    expect(subject).toBe('Lab report due Friday');
    expect(text).toBe(
      'From: Priya Shah <priya@example.com>\nSubject: Lab report due Friday\nDate: Tue, 22 Dec 2026 10:00:00 +0530\n\nPlease submit the lab report by Friday 5 PM.',
    );
  });

  it('cuts very long bodies', () => {
    const long = message({}, { mimeType: 'text/plain', body: { data: b64('a'.repeat(MAX_BODY_CHARS + 500)) } });
    const { subject, text } = messageText(long);
    expect(subject).toBe('(no subject)');
    expect(text.endsWith('…')).toBe(true);
    expect(text.length).toBeLessThan(MAX_BODY_CHARS + 50);
  });
});
