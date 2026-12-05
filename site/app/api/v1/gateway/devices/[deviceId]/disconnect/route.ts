import { NextResponse } from 'next/server'
import { accountFromApiKey } from '@/lib/api-auth'
import { db } from '@/lib/db'

export const runtime = 'nodejs'
const cors = { 'access-control-allow-origin': '*', 'access-control-allow-headers': 'x-api-key, authorization, content-type', 'access-control-allow-methods': 'POST, OPTIONS' }

export async function OPTIONS() { return new NextResponse(null, { status: 204, headers: cors }) }

export async function POST(_request: Request, { params }: { params: Promise<{ deviceId: string }> }) {
  const account = await accountFromApiKey()
  if (!account) return NextResponse.json({ error: 'Valid API key required.' }, { status: 401, headers: cors })
  const { deviceId } = await params
  const database = await db()
  const result = await database.execute({ sql: 'UPDATE devices SET status = ?, last_seen = ? WHERE id = ? AND account_id = ?', args: ['OFFLINE', new Date().toISOString(), deviceId, account.id] })
  if (!result.rowsAffected) return NextResponse.json({ error: 'Device not found.' }, { status: 404, headers: cors })
  return NextResponse.json({ success: true, deviceId, status: 'OFFLINE' }, { headers: cors })
}
