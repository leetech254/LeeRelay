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
  const database = await db()
  const device = await database.execute({ sql: 'SELECT id FROM devices WHERE id = ? AND account_id = ?', args: [deviceId, account.id] })
  if (!device.rows.length) return NextResponse.json({ error: 'Device not found.' }, { status: 404, headers: cors })
  await request.json().catch(() => null)
  return NextResponse.json({ success: true, accepted: true }, { headers: cors })
}
