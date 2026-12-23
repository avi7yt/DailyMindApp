# DailyMind email worker

Users get a private address like `k7f3q9xw2m4p@in.yourdomain.com` (shown in the app under
Settings → Connected apps → Email forwarding). Gmail forwards their mail there; this
Cloudflare Email Worker passes each email to the DailyMind API, which keeps only an AI summary
and any dated tasks. The worker stores nothing, never reads attachments, and signs every
request so nobody else can post to the API.

## One-time setup

You need a domain on Cloudflare (the free plan is enough). A subdomain such as
`in.yourdomain.com` keeps forwarding mail apart from any mail you already use on the domain.

1. **Pick a secret** (32+ random characters), e.g. `openssl rand -hex 32`.
2. **Backend (Render → dailymind-api → Environment):**
   - `INBOUND_EMAIL_DOMAIN` = `in.yourdomain.com`
   - `INBOUND_WEBHOOK_SECRET` = the secret
   Save; Render redeploys and runs the database migration.
3. **Deploy the worker** (from this folder):
   ```
   npm install
   npx wrangler login
   npx wrangler secret put INBOUND_WEBHOOK_SECRET   # paste the same secret
   npm run deploy
   ```
   If the API is not at `https://dailymind-api.onrender.com`, change `API_URL` in `wrangler.toml` first.
4. **Cloudflare dashboard → your domain → Email → Email Routing:**
   - Enable Email Routing for `in.yourdomain.com` and let Cloudflare add its MX and SPF records.
   - Routing rules → **Catch-all address** → Action **Send to a Worker** → `dailymind-email-worker`.

## Check it works

1. In the app: Settings → Connected apps → Email forwarding → Turn on. Copy the address.
2. In Gmail on the web: Settings → Forwarding and POP/IMAP → Add a forwarding address → paste it.
3. Within a few seconds the app shows Gmail's confirmation code. Enter it in Gmail.
4. Forward yourself a test email with a date in it (e.g. "Exam on Friday 10 AM"). It appears in
   Inbox within a minute.

If nothing arrives, look at the Render logs for `Forwarded email refused`:
- `unknown-sender`: the mail didn't come from the address the user signs in with.
- `unauthenticated`: the forwarded mail had no SPF/DKIM pass in `Authentication-Results`.
  Check one received email's headers in the worker logs (`npx wrangler tail`). Only while
  debugging, `INBOUND_REQUIRE_AUTH=false` on Render turns this check off.

## What is protected

- **Addresses** are 12 random characters; users can regenerate or turn them off.
- **Only the account owner** (manual forward or Gmail auto-forward) and Gmail's confirmation
  mail are accepted, and only with an SPF or DKIM pass.
- **Requests to the API** carry an HMAC-SHA256 signature and a timestamp (5-minute window).
- **Stored data**: for important mail, the subject, sender name, AI summary and dated
  suggestions. The email body is never stored. Cards the user never used are deleted after
  30 days.
- **Cost limits**: marketing, mailing lists, auto-replies and bounces are dropped before any
  AI call; at most 200 emails per user per day reach the AI.
