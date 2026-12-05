import { NextResponse } from 'next/server'
import { accountFromApiKey } from '@/lib/api-auth'
import { db } from '@/lib/db'
import { encryptSecret, hashToken, id, token } from '@/lib/security'

export const runtime = 'nodejs'

export async function GET() {
  const account = await accountFromApiKey()
  if (!account) return NextResponse.json({ error: 'Valid Bearer API key required.' }, { status: 401 })
  const database = await db()
  const result = await database.execute({ sql: 'SELECT id, url, events, active, created_at, updated_at FROM webhooks WHERE account_id = ? ORDER BY created_at DESC', args: [account.id] })
  return NextResponse.json({ webhooks: result.rows })
}

export async function POST(request: Request) {
  const account = await accountFromApiKey()
  if (!account) return NextResponse.json({ error: 'Valid Bearer API key required.' }, { status: 401 })
  const body = await request.json().catch(() => null) as { url?: string; events?: string[] } | null
  const url = body?.url?.trim() ?? ''
  const events = Array.isArray(body?.events) && body.events.length ? body.events.filter((event): event is string => typeof event === 'string').slice(0, 20) : ['message.sent', 'message.delivered', 'message.failed']
  try { new URL(url) } catch { return NextResponse.json({ error: 'A valid HTTPS webhook URL is required.' }, { status: 400 }) }
  if (!url.startsWith('https://')) return NextResponse.json({ error: 'Webhook URLs must use HTTPS.' }, { status: 400 })
  const secret = `whsec_${token()}`
  const webhookId = id()
  const now = new Date().toISOString()
  const database = await db()
  await database.execute({ sql: 'INSERT INTO webhooks (id, account_id, url, secret_hash, secret_ciphertext, events, active, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, 1, ?, ?)', args: [webhookId, account.id, url, hashToken(secret), encryptSecret(secret), JSON.stringify(events), now, now] })
  return NextResponse.json({ webhook: { id: webhookId, url, events, active: true, createdAt: now }, signingSecret: secret, warning: 'Copy the signing secret now. It is never shown again.' }, { status: 201 })
}
