import { NextResponse } from 'next/server'
import { accountFromApiKey } from '@/lib/api-auth'
import { db } from '@/lib/db'
import { id } from '@/lib/security'

export const runtime = 'nodejs'

const headers = { 'access-control-allow-origin': '*', 'access-control-allow-headers': 'authorization, content-type', 'access-control-allow-methods': 'GET, POST, OPTIONS' }

export async function OPTIONS() { return new NextResponse(null, { status: 204, headers }) }

export async function GET(request: Request) {
  const account = await accountFromApiKey()
  if (!account) return NextResponse.json({ error: 'Valid Bearer API key required.' }, { status: 401, headers })
  const status = new URL(request.url).searchParams.get('status')
  const database = await db()
  const result = await database.execute({
    sql: status ? 'SELECT id, batch_id, recipient, body, status, device_id, requested_at, sent_at, delivered_at, error_message FROM messages WHERE account_id = ? AND status = ? ORDER BY requested_at DESC LIMIT 500' : 'SELECT id, batch_id, recipient, body, status, device_id, requested_at, sent_at, delivered_at, error_message FROM messages WHERE account_id = ? ORDER BY requested_at DESC LIMIT 500',
    args: status ? [account.id, status] : [account.id],
  })
  return NextResponse.json({ messages: result.rows }, { headers })
}

export async function POST(request: Request) {
  const account = await accountFromApiKey()
  if (!account) return NextResponse.json({ error: 'Valid Bearer API key required.' }, { status: 401, headers })
  const body = await request.json().catch(() => null) as { recipients?: unknown; message?: string; deviceId?: string } | null
  const recipients = Array.isArray(body?.recipients) ? [...new Set(body.recipients.filter((value): value is string => typeof value === 'string').map(value => value.trim()).filter(Boolean))] : []
  const message = body?.message?.trim() ?? ''
  if (!recipients.length || !message) return NextResponse.json({ error: 'recipients and message are required.' }, { status: 400, headers })
  if (message.length > 10000 || recipients.length > 5000) return NextResponse.json({ error: 'Message or recipient list is too large.' }, { status: 400, headers })
  const database = await db()
  const batchId = id()
  const now = new Date().toISOString()
  await database.batch(recipients.map(recipient => ({ sql: "INSERT INTO messages (id, account_id, batch_id, recipient, body, status, device_id, requested_at) VALUES (?, ?, ?, ?, ?, 'QUEUED', ?, ?)", args: [id(), account.id, batchId, recipient, message, body?.deviceId || null, now] })))
  return NextResponse.json({ batchId, queued: recipients.length, status: 'QUEUED', note: 'Queued remotely. A connected LeeRelay Android transport is required for carrier sending.' }, { status: 201, headers })
}
