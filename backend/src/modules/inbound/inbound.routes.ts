import express, { Router } from 'express';
import { z } from 'zod';
import { env } from '../../config/env.js';
import { logger } from '../../config/logger.js';
import { verifySignature } from '../../services/emailForward/rules.js';
import { isEmailForwardAvailable, receive } from '../../services/emailForward/service.js';

/**
 * POST /inbound/email: one forwarded email from the Cloudflare email worker.
 * Not user-authenticated; every request must carry a fresh HMAC signature instead.
 * Mounted before the app's JSON parser, so the signature is checked on the exact bytes sent.
 */
export const inboundRouter = Router();

const inboundEmailSchema = z.object({
  to: z.string().min(3).max(320),
  envelopeFrom: z.string().max(320).default(''),
  from: z.string().max(500).nullable().default(null),
  subject: z.string().max(1000).nullable().default(null),
  date: z.string().max(200).nullable().default(null),
  messageId: z.string().max(1000).nullable().default(null),
  text: z.string().max(20_000).default(''),
  headers: z.record(z.string(), z.string().max(4000)).default({}),
});

inboundRouter.post('/email', express.raw({ type: '*/*', limit: '256kb' }), async (req, res) => {
  if (!isEmailForwardAvailable()) {
    res.status(503).json({ success: false, error: { code: 'NOT_CONFIGURED', message: 'Email forwarding is off' } });
    return;
  }
  const body = Buffer.isBuffer(req.body) ? req.body.toString('utf8') : '';
  const ok = verifySignature(
    env.INBOUND_WEBHOOK_SECRET,
    req.get('x-dailymind-timestamp'),
    req.get('x-dailymind-signature'),
    body,
  );
  if (!ok) {
    res.status(401).json({ success: false, error: { code: 'BAD_SIGNATURE', message: 'Invalid signature' } });
    return;
  }
  let parsed;
  try {
    parsed = inboundEmailSchema.safeParse(JSON.parse(body));
  } catch {
    parsed = null;
  }
  if (!parsed?.success) {
    res.status(400).json({ success: false, error: { code: 'BAD_REQUEST', message: 'Invalid email payload' } });
    return;
  }
  const email = {
    ...parsed.data,
    headers: Object.fromEntries(Object.entries(parsed.data.headers).map(([k, v]) => [k.toLowerCase(), v])),
  };
  try {
    const outcome = await receive(email);
    // The worker bounces mail for unknown addresses; everything else is accepted silently.
    res.status(200).json({ success: true, data: { outcome } });
  } catch (error) {
    logger.error({ err: error }, 'Forwarded email failed');
    res.status(500).json({ success: false, error: { code: 'INTERNAL', message: 'Could not process email' } });
  }
});
