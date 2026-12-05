# LeeRelay Site

This is the public LeeRelay download homepage and account/API service. It is a Next.js application designed for Vercel Hobby with Turso/libSQL as the durable account database.

## What is stored in Turso

The server stores website accounts, password hashes, sessions, API-key hashes and prefixes, and webhook definitions. Plaintext passwords and API keys are never stored. Webhook signing secrets are encrypted with `SESSION_SECRET` for signed delivery, while their hashes are retained for metadata security. An API key or webhook signing secret is shown only at creation time.

The Android SMS gateway remains phone-local. SMS queue, history, SIM selection, pacing, and direct SmsManager sending do not require this website. The API routes here manage account and integration metadata; they do not falsely claim to send SMS without a connected transport.

The signed-in web console at `/dashboard` adds a durable web queue, CSV recipient import, message history, and device/SIM records. `POST /api/messages` stores one or many recipients as `QUEUED`; `GET /api/messages` returns the latest 250 records; `GET/POST /api/devices` manages the phone transport records. A real Android transport must report callbacks before the website can truthfully show SENT or DELIVERED.

## Environment variables

Set these in Vercel Project Settings → Environment Variables for Production and Preview as appropriate:

```text
TURSO_DATABASE_URL=libsql://your-database.turso.io
TURSO_AUTH_TOKEN=...
SESSION_SECRET=...
NEXT_PUBLIC_SITE_URL=https://relay.leetec.xyz
NEXT_PUBLIC_RELEASE_VERSION=2.12.0
NEXT_PUBLIC_RELEASE_APK_URL=https://github.com/leetech254/LeeRelay/releases/download/leerelay-v2.12.0/LeeRelay-v2.12.0-phone-only.apk
NEXT_PUBLIC_RELEASE_SHA256=fd8c1d1fa91b77f35eaa8545f7f3b116d277ca9ee093ce29db48f19e35a6fabf
```

After the first request, the service creates the required tables in Turso. The account endpoints are `POST /api/account` with `action: register`, `login`, `logout`, or `create_api_key`; `GET /api/account` returns the signed-in account; and `DELETE /api/account/keys/:id` revokes a key. API integrations use `Authorization: Bearer <key>` with `GET/POST /api/v1/webhooks`, `DELETE /api/v1/webhooks/:id`, `POST /api/v1/webhooks/:id/test`, and `GET /api/v1/me`. The test route sends a signed `webhook.test` request with `x-leerelay-signature: v1=<hex HMAC-SHA256>` and timestamp headers.

Remote message integrations use `POST/GET /api/v1/messages`, `PATCH /api/v1/messages/:id`, and `GET/POST /api/v1/devices`. These routes accept bearer API keys, include CORS headers for browser-based integrations, support up to 5,000 recipients per queue request, and return durable Turso records. See `/api-docs` for copy-ready curl examples.

## Vercel Hobby deployment

Import this `site/` directory as the Vercel project root, keep the framework as Next.js, add the environment variables above, and deploy. Vercel Hobby supports the server-rendered route handlers used here; Turso provides durable storage outside the ephemeral function filesystem.
