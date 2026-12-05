import { NextResponse } from 'next/server'
import { accountFromApiKey } from '@/lib/api-auth'
import { db } from '@/lib/db'

export const runtime = 'nodejs'
const cors = { 'access-control-allow-origin': '*', 'access-control-allow-headers': 'x-api-key, authorization, content-type', 'access-control-allow-methods': 'POST, OPTIONS' }

export async function OPTIONS() { return new NextResponse(null, { status: 204, headers: cors }) }

export async function POST(request: Request, { params }: { params: Promise<{ deviceId: string }> }) {
  const account = await accountFromApiKey()
  if (!account) return NextResponse.json({ error: 'Valid API key required.' }, { status: 401, headers: cors })
  const { deviceId } = await params
  const body = await request.json().catch(() => ({})) as { limit?: number } | null
  const limit = Math.min(Math.max(Number(body?.limit ?? 25), 1), 100)
  const database = await db()
  const device = await database.execute({ sql: 'SELECT id FROM devices WHERE id = ? AND account_id = ?', args: [deviceId, account.id] })
  if (!device.rows.length) return NextResponse.json({ error: 'Device not found.' }, { status: 404, headers: cors })
  const result = await database.execute({ sql: 'SELECT id, batch_id, recipient, body FROM messages WHERE account_id = ? AND status = \'QUEUED\' AND (device_id IS NULL OR device_id = ?) ORDER BY requested_at ASC LIMIT ?', args: [account.id, deviceId, limit] })
  const rows = result.rows as unknown as Array<{ id: string; batch_id: string; recipient: string; body: string }>
  if (rows.length) await database.batch(rows.map(row => ({ sql: 'UPDATE messages SET device_id = ? WHERE id = ? AND account_id = ? AND status = \'QUEUED\'', args: [deviceId, row.id, account.id] })))
  const data = rows.map(row => ({ recipients: [row.recipient], message: row.body, smsId: row.id, smsBatchId: row.batch_id }))
  return NextResponse.json({ data, more: rows.length === limit, retryAfterSeconds: 5, config: {} }, { headers: cors })
}
