import { NextResponse } from 'next/server'
import { currentAccount } from '@/lib/account'
import { db } from '@/lib/db'
import { id } from '@/lib/security'

export const runtime = 'nodejs'

export async function GET() {
  const account = await currentAccount()
  if (!account) return NextResponse.json({ error: 'Authentication required.' }, { status: 401 })
  const database = await db()
  const result = await database.execute({ sql: 'SELECT id, batch_id, recipient, body, status, device_id, requested_at, sent_at, delivered_at, error_message FROM messages WHERE account_id = ? ORDER BY requested_at DESC LIMIT 250', args: [account.id] })
  return NextResponse.json({ messages: result.rows })
}

export async function POST(request: Request) {
  const account = await currentAccount()
  if (!account) return NextResponse.json({ error: 'Authentication required.' }, { status: 401 })
  const body = await request.json().catch(() => null) as { recipients?: unknown; message?: string; deviceId?: string } | null
  const recipients = Array.isArray(body?.recipients) ? [...new Set(body.recipients.filter((value): value is string => typeof value === 'string').map(value => value.trim()).filter(Boolean))] : []
  const message = body?.message?.trim() ?? ''
  if (!recipients.length || !message) return NextResponse.json({ error: 'Add at least one recipient and a message.' }, { status: 400 })
  if (message.length > 10000 || recipients.length > 5000) return NextResponse.json({ error: 'Message or recipient list is too large.' }, { status: 400 })
  const database = await db()
  const batchId = id()
  const now = new Date().toISOString()
  await database.batch(recipients.map(recipient => ({ sql: 'INSERT INTO messages (id, account_id, batch_id, recipient, body, status, device_id, requested_at) VALUES (?, ?, ?, ?, ?, \'QUEUED\', ?, ?)', args: [id(), account.id, batchId, recipient, message, body?.deviceId || null, now] })))
  return NextResponse.json({ batchId, queued: recipients.length, status: 'QUEUED', note: 'Messages are durable in the web queue. Delivery requires an online LeeRelay Android transport.' }, { status: 201 })
}
