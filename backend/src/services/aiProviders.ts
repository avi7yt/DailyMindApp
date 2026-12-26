import Anthropic from '@anthropic-ai/sdk';
import { betaZodOutputFormat } from '@anthropic-ai/sdk/helpers/beta/zod';
import { z } from 'zod';
import { env } from '../config/env.js';
import { logger } from '../config/logger.js';

export type ProviderName = 'gemini' | 'groq' | 'anthropic';

/** Thrown by a provider call. `retryable` errors (rate limit, outage, timeout) may fall through to a backup provider. */
export class ProviderError extends Error {
  constructor(
    message: string,
    readonly kind: 'auth' | 'rate_limit' | 'unavailable' | 'blocked' | 'bad_output',
  ) {
    super(message);
  }

  get retryable(): boolean {
    return this.kind !== 'blocked';
  }
}

export interface ProviderRequest {
  system: string;
  user: string;
  /** Validates the provider's JSON. */
  schema: z.ZodType;
  /** Gemini's OpenAPI-style mirror of `schema`. Defaults to the inbox extraction shape. */
  geminiSchema?: Record<string, unknown>;
  temperature?: number;
  /** A photo the person attached. Only providers where supportsImages() is true can take one. */
  image?: ProviderImage;
}

export interface ProviderImage {
  mimeType: 'image/jpeg' | 'image/png' | 'image/webp';
  /** Base64, no data: prefix. */
  data: string;
}

/** Groq's text models can't see images; Gemini and Claude can. */
export function supportsImages(provider: ProviderName): boolean {
  return provider !== 'groq';
}

const REQUEST_TIMEOUT_MS = 60_000;

export function hasKey(provider: ProviderName): boolean {
  switch (provider) {
    case 'gemini':
      return env.GEMINI_API_KEY.length > 0;
    case 'groq':
      return env.GROQ_API_KEY.length > 0;
    case 'anthropic':
      return env.ANTHROPIC_API_KEY.length > 0;
  }
}

export async function callProvider(provider: ProviderName, request: ProviderRequest): Promise<unknown> {
  switch (provider) {
    case 'gemini':
      return callGemini(request);
    case 'groq':
      return callGroq(request);
    case 'anthropic':
      return callAnthropic(request);
  }
}

// ---------- shared HTTP ----------

async function postJson(provider: ProviderName, url: string, headers: Record<string, string>, body: unknown): Promise<any> {
  let res: Response;
  try {
    res = await fetch(url, {
      method: 'POST',
      headers: { 'content-type': 'application/json', ...headers },
      body: JSON.stringify(body),
      signal: AbortSignal.timeout(REQUEST_TIMEOUT_MS),
    });
  } catch (error) {
    logger.warn({ provider, err: (error as Error).message }, 'AI provider request did not complete');
    throw new ProviderError('network', 'unavailable');
  }

  if (res.ok) return res.json();

  // Log status and the provider's error text only: never the request, which holds the user's text.
  const detail = (await res.text().catch(() => '')).slice(0, 300);
  logger.warn({ provider, status: res.status, detail }, 'AI provider returned an error');
  if (res.status === 401 || res.status === 403 || (res.status === 400 && /api[_ ]?key/i.test(detail))) {
    throw new ProviderError('auth', 'auth');
  }
  if (res.status === 429) throw new ProviderError('rate limited', 'rate_limit');
  throw new ProviderError(`HTTP ${res.status}`, 'unavailable');
}

function parseJsonText(provider: ProviderName, text: string | undefined, schema: z.ZodType): unknown {
  if (!text) throw new ProviderError('empty output', 'bad_output');
  let json: unknown;
  try {
    // Some models wrap JSON in a ```json fence despite JSON mode.
    json = JSON.parse(text.replace(/^\s*```(?:json)?\s*|\s*```\s*$/g, ''));
  } catch {
    logger.warn({ provider }, 'AI provider returned invalid JSON');
    throw new ProviderError('invalid JSON', 'bad_output');
  }
  const parsed = schema.safeParse(json);
  if (!parsed.success) {
    logger.warn({ provider, issues: parsed.error.issues.slice(0, 3) }, 'AI provider JSON did not match the schema');
    throw new ProviderError('schema mismatch', 'bad_output');
  }
  return parsed.data;
}

// ---------- Google Gemini (free tier) ----------

/** Gemini's OpenAPI-style mirror of extractedItemSchema (one suggestion). */
export const geminiItemSchema = {
  type: 'OBJECT',
  properties: {
    kind: { type: 'STRING', enum: ['TASK', 'EVENT', 'DEADLINE', 'REMINDER'] },
    title: { type: 'STRING' },
    description: { type: 'STRING', nullable: true },
    date: { type: 'STRING', nullable: true, description: 'YYYY-MM-DD' },
    startTime: { type: 'STRING', nullable: true, description: 'HH:MM 24h' },
    endDate: { type: 'STRING', nullable: true, description: 'YYYY-MM-DD' },
    endTime: { type: 'STRING', nullable: true, description: 'HH:MM 24h' },
    priority: { type: 'STRING', enum: ['LOW', 'MEDIUM', 'HIGH', 'URGENT'] },
    confidence: { type: 'NUMBER' },
    ambiguityReason: { type: 'STRING', nullable: true },
  },
  required: [
    'kind', 'title', 'description', 'date', 'startTime', 'endDate', 'endTime', 'priority', 'confidence', 'ambiguityReason',
  ],
  propertyOrdering: [
    'kind', 'title', 'description', 'date', 'startTime', 'endDate', 'endTime', 'priority', 'confidence', 'ambiguityReason',
  ],
};

/** Gemini's OpenAPI-style response schema, mirroring the inbox extraction result. */
const geminiResponseSchema = {
  type: 'OBJECT',
  properties: {
    items: { type: 'ARRAY', items: geminiItemSchema },
  },
  required: ['items'],
};

/** Tries the main Gemini model, then the backup model when the first is overloaded or rate-limited. */
async function callGemini(request: ProviderRequest): Promise<unknown> {
  const models = [...new Set([env.GEMINI_MODEL, env.GEMINI_BACKUP_MODEL].filter(Boolean))];
  let lastError: unknown;
  for (const model of models) {
    try {
      return await callGeminiModel(model, request);
    } catch (error) {
      lastError = error;
      if (!(error instanceof ProviderError) || (error.kind !== 'unavailable' && error.kind !== 'rate_limit')) throw error;
    }
  }
  throw lastError;
}

async function callGeminiModel(
  modelName: string,
  { system, user, schema, geminiSchema, temperature, image }: ProviderRequest,
): Promise<unknown> {
  const parts: Record<string, unknown>[] = [{ text: user }];
  if (image) parts.unshift({ inlineData: { mimeType: image.mimeType, data: image.data } });
  const model = encodeURIComponent(modelName);
  const data = await postJson(
    'gemini',
    `https://generativelanguage.googleapis.com/v1beta/models/${model}:generateContent`,
    { 'x-goog-api-key': env.GEMINI_API_KEY },
    {
      systemInstruction: { parts: [{ text: system }] },
      contents: [{ role: 'user', parts }],
      generationConfig: {
        responseMimeType: 'application/json',
        responseSchema: geminiSchema ?? geminiResponseSchema,
        temperature: temperature ?? 0.2,
        maxOutputTokens: 8192,
      },
    },
  );

  if (data?.promptFeedback?.blockReason) throw new ProviderError('prompt blocked', 'blocked');
  const candidate = data?.candidates?.[0];
  const finish: string | undefined = candidate?.finishReason;
  if (finish === 'SAFETY' || finish === 'PROHIBITED_CONTENT' || finish === 'BLOCKLIST') {
    throw new ProviderError('response blocked', 'blocked');
  }
  if (finish === 'MAX_TOKENS') throw new ProviderError('output cut off', 'bad_output');
  const text = (candidate?.content?.parts ?? [])
    .filter((p: { thought?: boolean }) => !p.thought)
    .map((p: { text?: string }) => p.text ?? '')
    .join('');
  return parseJsonText('gemini', text, schema);
}

// ---------- Groq (free tier, OpenAI-compatible) ----------

async function callGroq({ system, user, schema, image }: ProviderRequest): Promise<unknown> {
  // The chain never sends a photo here (see visionChain); fail rather than answer without it.
  if (image) throw new ProviderError('no image support', 'unavailable');
  // JSON mode only guarantees valid JSON, so the shape goes in the prompt and is checked with Zod.
  const shape = JSON.stringify(z.toJSONSchema(schema));
  const data = await postJson(
    'groq',
    'https://api.groq.com/openai/v1/chat/completions',
    { authorization: `Bearer ${env.GROQ_API_KEY}` },
    {
      model: env.GROQ_MODEL,
      temperature: 0.2,
      max_tokens: 8192,
      response_format: { type: 'json_object' },
      messages: [
        { role: 'system', content: `${system}\n\nReply with only a JSON object matching this JSON Schema:\n${shape}` },
        { role: 'user', content: user },
      ],
    },
  );
  const choice = data?.choices?.[0];
  if (choice?.finish_reason === 'length') throw new ProviderError('output cut off', 'bad_output');
  if (choice?.finish_reason === 'content_filter') throw new ProviderError('response blocked', 'blocked');
  return parseJsonText('groq', choice?.message?.content, schema);
}

// ---------- Anthropic Claude (paid) ----------

let anthropic: Anthropic | null = null;

async function callAnthropic({ system, user, schema, image }: ProviderRequest): Promise<unknown> {
  const content: Anthropic.Beta.Messages.BetaContentBlockParam[] = [{ type: 'text', text: user }];
  if (image) {
    content.unshift({ type: 'image', source: { type: 'base64', media_type: image.mimeType, data: image.data } });
  }
  anthropic ??= new Anthropic({ apiKey: env.ANTHROPIC_API_KEY, timeout: 90_000 });
  let response;
  try {
    response = await anthropic.beta.messages.parse({
      model: env.ANTHROPIC_MODEL,
      max_tokens: 16000,
      output_config: { effort: 'medium', format: betaZodOutputFormat(schema) },
      // If the primary model declines, the API retries on a suitable fallback model in the same call.
      betas: ['server-side-fallback-2026-07-01'],
      fallbacks: 'default',
      system,
      messages: [{ role: 'user', content }],
    });
  } catch (error) {
    if (error instanceof Anthropic.AuthenticationError) throw new ProviderError('auth', 'auth');
    if (error instanceof Anthropic.RateLimitError) throw new ProviderError('rate limited', 'rate_limit');
    if (error instanceof Anthropic.APIError) {
      logger.warn({ provider: 'anthropic', status: error.status }, 'AI provider returned an error');
      throw new ProviderError(`HTTP ${error.status}`, 'unavailable');
    }
    throw error;
  }
  if (response.stop_reason === 'refusal') throw new ProviderError('refused', 'blocked');
  if (response.stop_reason === 'max_tokens' || !response.parsed_output) {
    throw new ProviderError('no parsable output', 'bad_output');
  }
  return response.parsed_output;
}
