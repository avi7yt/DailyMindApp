import { describe, expect, it, vi } from 'vitest';

const { visionChainMock, callProviderMock, taskFindMany } = vi.hoisted(() => ({
  visionChainMock: vi.fn(),
  callProviderMock: vi.fn(),
  taskFindMany: vi.fn(),
}));

vi.mock('../src/config/database.js', () => ({
  prisma: { task: { findMany: taskFindMany }, event: { findMany: vi.fn().mockResolvedValue([]) } },
}));
vi.mock('../src/services/aiProviders.js', async (importOriginal) => ({
  ...(await importOriginal<typeof import('../src/services/aiProviders.js')>()),
  callProvider: callProviderMock,
}));
vi.mock('../src/services/aiExtractor.js', async (importOriginal) => ({
  ...(await importOriginal<typeof import('../src/services/aiExtractor.js')>()),
  visionChain: visionChainMock,
}));

import { askAssistant, buildUserPrompt } from '../src/services/assistant/assistant.js';

const TZ = 'Asia/Kolkata';
const now = new Date('2026-12-27T06:00:00Z'); // Sun 27 Dec, 11:30 IST
const dayLines = (prompt: string) => prompt.split('\n').filter((l) => /^\d{4}-\d{2}-\d{2} = /.test(l));

describe('photo prompt', () => {
  it('gives five weeks of dates and says a photo was sent', () => {
    const prompt = buildUserPrompt('', [], '', TZ, now, true);
    expect(dayLines(prompt)).toHaveLength(35);
    expect(dayLines(prompt).at(-1)).toMatch(/^2027-01-30 = /);
    expect(prompt).toContain('The person sent a photo');
    expect(prompt).not.toContain('with this message');
  });

  it('includes the message typed with the photo', () => {
    expect(buildUserPrompt('', [], 'add these', TZ, now, true)).toContain('The person sent a photo with this message: add these');
  });

  it('keeps two weeks of dates for text questions', () => {
    const prompt = buildUserPrompt('', [], 'hi', TZ, now);
    expect(dayLines(prompt)).toHaveLength(14);
    expect(prompt).not.toContain('photo');
  });
});

describe('askAssistant with a photo', () => {
  const photo = { mimeType: 'image/jpeg' as const, data: 'QUJD' };
  const openTask = { id: 'task-1', title: 'Submit report', status: 'TODO', priority: 'HIGH', dueAt: null, completedAt: null };
  const answerWithChanges = {
    reply: 'Found these',
    actions: [
      { type: 'COMPLETE_TASK', targetRef: 'T1', title: null, date: null, startTime: null, endDate: null, endTime: null, priority: null, summary: 'Complete' },
      { type: 'CREATE_TASK', targetRef: null, title: 'Read chapter 4', date: '2026-12-29', startTime: null, endDate: null, endTime: null, priority: null, summary: 'New task' },
    ],
  };

  it('only proposes new items when the photo came without a typed message', async () => {
    visionChainMock.mockReturnValue(['gemini']);
    taskFindMany.mockResolvedValue([openTask]);
    callProviderMock.mockResolvedValue(answerWithChanges);
    const reply = await askAssistant({ userId: 'u', message: '', history: [], timezone: TZ, now, image: photo });
    expect(reply.actions.map((a) => a.type)).toEqual(['CREATE_TASK']);
  });

  it('allows changes to existing items when the person typed an instruction with the photo', async () => {
    visionChainMock.mockReturnValue(['gemini']);
    taskFindMany.mockResolvedValue([openTask]);
    callProviderMock.mockResolvedValue(answerWithChanges);
    const reply = await askAssistant({ userId: 'u', message: 'mark the report done and add the rest', history: [], timezone: TZ, now, image: photo });
    expect(reply.actions.map((a) => a.type)).toEqual(['COMPLETE_TASK', 'CREATE_TASK']);
  });

  it('says the photo could not be read when no provider can see images', async () => {
    visionChainMock.mockReturnValue([]);
    taskFindMany.mockResolvedValue([]);
    await expect(
      askAssistant({ userId: 'u', message: '', history: [], timezone: TZ, now, image: { mimeType: 'image/jpeg', data: 'QUJD' } }),
    ).rejects.toThrow("Couldn't read the photo right now. Try again in a minute.");
  });
});
