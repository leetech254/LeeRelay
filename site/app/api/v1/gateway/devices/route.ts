import { NextResponse } from 'next/server'
import { accountFromApiKey } from '@/lib/api-auth'
import { db } from '@/lib/db'
import { id } from '@/lib/security'

export const runtime = 'nodejs'
const cors = { 'access-control-allow-origin': '*', 'access-control-allow-headers': 'x-api-key, authorization, content-type', 'access-control-allow-methods': 'GET, POST, OPTIONS' }

export async function OPTIONS() { return new NextResponse(null, { status: 204, headers: cors }) }

export async function GET() {
  const account = await accountFromApiKey()
  if (!account) return NextResponse.json({ error: 'Valid API key required.' }, { status: 401, headers: cors })
  const database = await db()
  const result = await database.execute({ sql: 'SELECT id, name, phone_number, selected_sim, status, last_seen, created_at FROM devices WHERE account_id = ? ORDER BY created_at DESC', args: [account.id] })
  return NextResponse.json({ data: result.rows }, { headers: cors })
}

export async function POST(request: Request) {
  const account = await accountFromApiKey()
  if (!account) return NextResponse.json({ error: 'Valid API key required.' }, { status: 401, headers: cors })
  const body = await request.json().catch(() => null) as { name?: string; phoneNumber?: string; selectedSim?: string } | null
  const name = body?.name?.trim() || 'LeeRelay Android'
  const now = new Date().toISOString()
  const deviceId = id()
  const database = await db()
  await database.execute({ sql: 'INSERT INTO devices (id, account_id, name, phone_number, selected_sim, status, last_seen, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)', args: [deviceId, account.id, name, body?.phoneNumber?.trim() || null, body?.selectedSim?.trim() || null, 'ONLINE', now, now] })
  return NextResponse.json({ success: true, data: { _id: deviceId, id: deviceId, name, status: 'ONLINE', lastSeen: now } }, { status: 201, headers: cors })
}
