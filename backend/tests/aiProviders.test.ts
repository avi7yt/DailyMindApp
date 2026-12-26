import { afterEach, describe, expect, it, vi } from 'vitest';
import { z } from 'zod';
import { callProvider, supportsImages } from '../src/services/aiProviders.js';

const schema = z.object({ reply: z.string() });

function stubGemini() {
  const fetchMock = vi.fn().mockResolvedValue(
    new Response(
      JSON.stringify({ candidates: [{ finishReason: 'STOP', content: { parts: [{ text: '{"reply":"ok"}' }] } }] }),
      { status: 200, headers: { 'content-type': 'application/json' } },
    ),
  );
  vi.stubGlobal('fetch', fetchMock);
  return fetchMock;
}

const sentParts = (fetchMock: ReturnType<typeof vi.fn>) =>
  JSON.parse(fetchMock.mock.calls[0][1].body as string).contents[0].parts;

describe('image support', () => {
  afterEach(() => vi.unstubAllGlobals());

  it('knows which providers can see images', () => {
    expect(supportsImages('gemini')).toBe(true);
    expect(supportsImages('anthropic')).toBe(true);
    expect(supportsImages('groq')).toBe(false);
  });

  it('sends the photo to Gemini before the text', async () => {
    const fetchMock = stubGemini();
    await callProvider('gemini', {
      system: 's',
      user: 'question',
      schema,
      image: { mimeType: 'image/jpeg', data: 'QUJD' },
    });
    const parts = sentParts(fetchMock);
    expect(parts[0]).toEqual({ inlineData: { mimeType: 'image/jpeg', data: 'QUJD' } });
    expect(parts.at(-1)).toEqual({ text: 'question' });
  });

  it('sends only text when there is no photo', async () => {
    const fetchMock = stubGemini();
    await callProvider('gemini', { system: 's', user: 'question', schema });
    expect(sentParts(fetchMock)).toEqual([{ text: 'question' }]);
  });
});
