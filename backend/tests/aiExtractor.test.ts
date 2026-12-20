import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { env } from '../src/config/env.js';
import { AiExtractionError, AiUnavailableError, extractItems, providerChain } from '../src/services/aiExtractor.js';

const saved = { ...env };
const fetchMock = vi.fn();

const item = {
  kind: 'EVENT', title: 'Physics lab', description: 'Room 204', date: '2026-12-22', startTime: '10:00',
  endDate: null, endTime: null, priority: 'MEDIUM', confidence: 0.9, ambiguityReason: null,
};

function geminiOk(payload: unknown) {
  return new Response(
    JSON.stringify({ candidates: [{ finishReason: 'STOP', content: { parts: [{ text: JSON.stringify(payload) }] } }] }),
    { status: 200 },
  );
}
function groqOk(payload: unknown) {
  return new Response(
    JSON.stringify({ choices: [{ finish_reason: 'stop', message: { content: JSON.stringify(payload) } }] }),
    { status: 200 },
  );
}

beforeEach(() => {
  vi.stubGlobal('fetch', fetchMock);
  Object.assign(env, { AI_PROVIDER: 'gemini', GEMINI_API_KEY: 'g', GROQ_API_KEY: '', ANTHROPIC_API_KEY: '' });
});
afterEach(() => {
  Object.assign(env, saved);
  fetchMock.mockReset();
  vi.unstubAllGlobals();
});

describe('providerChain', () => {
  it('uses the configured provider first, then other free providers with keys', () => {
    env.GROQ_API_KEY = 'q';
    expect(providerChain()).toEqual(['gemini', 'groq']);
  });
  it('never adds the paid provider as an automatic backup', () => {
    env.ANTHROPIC_API_KEY = 'a';
    expect(providerChain()).toEqual(['gemini']);
  });
  it('is empty when disabled or no key is set', () => {
    env.GEMINI_API_KEY = '';
    expect(providerChain()).toEqual([]);
    env.GEMINI_API_KEY = 'g';
    env.AI_PROVIDER = 'disabled';
    expect(providerChain()).toEqual([]);
  });
});

describe('extractItems', () => {
  it('parses Gemini output', async () => {
    fetchMock.mockResolvedValueOnce(geminiOk({ items: [item] }));
    const items = await extractItems('Physics lab Tuesday 10am', 'Asia/Kolkata');
    expect(items).toEqual([item]);
    const [url, init] = fetchMock.mock.calls[0];
    expect(url).toContain('generativelanguage.googleapis.com');
    expect(init.headers['x-goog-api-key']).toBe('g');
  });

  it('tries the backup Gemini model when the main one is overloaded', async () => {
    fetchMock
      .mockResolvedValueOnce(new Response('high demand', { status: 503 }))
      .mockResolvedValueOnce(geminiOk({ items: [item] }));
    expect(await extractItems('x', 'Asia/Kolkata')).toEqual([item]);
    expect(fetchMock.mock.calls[0][0]).toContain(env.GEMINI_MODEL);
    expect(fetchMock.mock.calls[1][0]).toContain(env.GEMINI_BACKUP_MODEL);
  });

  it('falls back to Groq when Gemini is rate limited, filling missing null fields', async () => {
    env.GROQ_API_KEY = 'q';
    fetchMock
      .mockResolvedValueOnce(new Response('quota', { status: 429 }))
      .mockResolvedValueOnce(new Response('quota', { status: 429 }))
      .mockResolvedValueOnce(groqOk({ items: [{ kind: 'TASK', title: 'Submit lab report', date: '2026-12-25', priority: 'HIGH', confidence: '0.8' }] }));
    const items = await extractItems('Submit the lab report by Friday', 'Asia/Kolkata');
    expect(items[0]).toMatchObject({ kind: 'TASK', title: 'Submit lab report', startTime: null, confidence: 0.8 });
    expect(fetchMock.mock.calls[2][0]).toContain('api.groq.com');
  });

  it('reports busy when every provider is rate limited', async () => {
    fetchMock.mockResolvedValue(new Response('quota', { status: 429 }));
    await expect(extractItems('x', 'Asia/Kolkata')).rejects.toBeInstanceOf(AiExtractionError);
  });

  it('reports not configured when the key is rejected', async () => {
    fetchMock.mockResolvedValueOnce(new Response('{"error":{"message":"API key not valid"}}', { status: 400 }));
    await expect(extractItems('x', 'Asia/Kolkata')).rejects.toBeInstanceOf(AiUnavailableError);
  });

  it('does not retry on another provider when content is blocked', async () => {
    env.GROQ_API_KEY = 'q';
    fetchMock.mockResolvedValueOnce(new Response(JSON.stringify({ promptFeedback: { blockReason: 'SAFETY' } }), { status: 200 }));
    await expect(extractItems('x', 'Asia/Kolkata')).rejects.toThrow("can't process");
    expect(fetchMock).toHaveBeenCalledTimes(1);
  });
});
