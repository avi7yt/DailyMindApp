import 'dotenv/config';
import { z } from 'zod';

const envSchema = z.object({
  NODE_ENV: z.enum(['development', 'test', 'production']).default('development'),
  PORT: z.coerce.number().int().positive().default(3000),
  API_PREFIX: z.string().default('/api/v1'),
  DATABASE_URL: z.string().min(1, 'DATABASE_URL is required'),
  JWT_ACCESS_SECRET: z.string().min(16, 'JWT_ACCESS_SECRET must be at least 16 characters'),
  JWT_REFRESH_SECRET: z.string().min(16, 'JWT_REFRESH_SECRET must be at least 16 characters'),
  JWT_ACCESS_EXPIRES_IN: z.string().default('15m'),
  JWT_REFRESH_EXPIRES_IN: z.string().default('30d'),
  GOOGLE_CLIENT_ID: z.string().optional().default(''),
  // Google Calendar sync: the secret of the same Web OAuth client, plus a key that encrypts
  // stored Google refresh tokens (any random string of 32+ characters).
  GOOGLE_CLIENT_SECRET: z.string().optional().default(''),
  TOKEN_ENCRYPTION_KEY: z.string().optional().default(''),
  // Notion import: a public Notion integration (notion.so/profile/integrations). The redirect URI
  // must match the one registered there exactly, e.g.
  // https://dailymind-api.onrender.com/api/v1/integrations/notion/callback
  NOTION_CLIENT_ID: z.string().optional().default(''),
  NOTION_CLIENT_SECRET: z.string().optional().default(''),
  NOTION_REDIRECT_URI: z.string().optional().default(''),
  // AI capture (Inbox extraction). Gemini and Groq have free tiers; any free provider with a key is a backup.
  AI_PROVIDER: z.enum(['gemini', 'groq', 'anthropic', 'disabled']).default('gemini'),
  GEMINI_API_KEY: z.string().optional().default(''),
  GEMINI_MODEL: z.string().default('gemini-flash-lite-latest'),
  GEMINI_BACKUP_MODEL: z.string().default('gemini-flash-latest'),
  GROQ_API_KEY: z.string().optional().default(''),
  GROQ_MODEL: z.string().default('llama-3.3-70b-versatile'),
  ANTHROPIC_API_KEY: z.string().optional().default(''),
  ANTHROPIC_MODEL: z.string().default('claude-opus-5-5'),
  // Email forwarding: users forward mail to <token>@INBOUND_EMAIL_DOMAIN. A Cloudflare Email Worker
  // (cloudflare/email-worker) posts each email to /inbound/email, signed with INBOUND_WEBHOOK_SECRET.
  INBOUND_EMAIL_DOMAIN: z.string().trim().toLowerCase().optional().default(''),
  INBOUND_WEBHOOK_SECRET: z.string().optional().default('')
    .refine((v) => v === '' || v.length >= 32, 'INBOUND_WEBHOOK_SECRET must be at least 32 characters'),
  // Refuse forwarded mail without an SPF or DKIM pass. Only turn off to debug a new setup.
  INBOUND_REQUIRE_AUTH: z.enum(['true', 'false']).default('true').transform((v) => v === 'true'),
  DEFAULT_TIMEZONE: z.string().default('Asia/Kolkata'),
  MAX_UPLOAD_SIZE_MB: z.coerce.number().int().positive().default(10),
  CORS_ORIGIN: z.string().default('*'),
});

const parsed = envSchema.safeParse(process.env);

if (!parsed.success) {
  const details = parsed.error.issues
    .map((issue) => `${issue.path.join('.')}: ${issue.message}`)
    .join('\n  - ');
  throw new Error(`Invalid environment configuration:\n  - ${details}`);
}

export const env = parsed.data;
