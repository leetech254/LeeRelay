import { NextResponse } from 'next/server'
import { accountFromApiKey } from '@/lib/api-auth'
import { db } from '@/lib/db'

export const runtime = 'nodejs'
const cors = { 'access-control-allow-origin': '*', 'access-control-allow-headers': 'x-api-key, authorization, content-type', 'access-control-allow-methods': 'GET, OPTIONS' }

export async function OPTIONS() { return new NextResponse(null, { status: 204, headers: cors }) }

export async function GET(_request: Request, { params }: { params: Promise<{ deviceId: string }> }) {
  const account = await accountFromApiKey()
  if (!account) return NextResponse.json({ error: 'Valid API key required.' }, { status: 401, headers: cors })
  const { deviceId } = await params
  const database = await db()
  const device = await database.execute({ sql: 'SELECT id FROM devices WHERE id = ? AND account_id = ?', args: [deviceId, account.id] })
  if (!device.rows.length) return NextResponse.json({ error: 'Device not found.' }, { status: 404, headers: cors })
  const result = await database.execute({ sql: 'SELECT id, batch_id, recipient, body FROM messages WHERE account_id = ? AND status = \'QUEUED\' AND (device_id IS NULL OR device_id = ?) ORDER BY requested_at ASC LIMIT 100', args: [account.id, deviceId] })
  const data = result.rows.map(row => ({ recipients: [(row as unknown as { recipient: string }).recipient], message: (row as unknown as { body: string }).body, smsId: (row as unknown as { id: string }).id, smsBatchId: (row as unknown as { batch_id: string }).batch_id }))
  return NextResponse.json({ data }, { headers: cors })
}
