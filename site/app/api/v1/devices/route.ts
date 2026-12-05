import { NextResponse } from 'next/server'
import { accountFromApiKey } from '@/lib/api-auth'
import { db } from '@/lib/db'
import { id } from '@/lib/security'

export const runtime = 'nodejs'
const headers = { 'access-control-allow-origin': '*', 'access-control-allow-headers': 'authorization, content-type', 'access-control-allow-methods': 'GET, POST, OPTIONS' }

export async function OPTIONS() { return new NextResponse(null, { status: 204, headers }) }

export async function GET() {
  const account = await accountFromApiKey()
  if (!account) return NextResponse.json({ error: 'Valid Bearer API key required.' }, { status: 401, headers })
  const database = await db()
  const result = await database.execute({ sql: 'SELECT id, name, phone_number, selected_sim, status, last_seen, created_at FROM devices WHERE account_id = ? ORDER BY created_at DESC', args: [account.id] })
  return NextResponse.json({ devices: result.rows }, { headers })
}

export async function POST(request: Request) {
  const account = await accountFromApiKey()
  if (!account) return NextResponse.json({ error: 'Valid Bearer API key required.' }, { status: 401, headers })
  const body = await request.json().catch(() => null) as { deviceId?: string; name?: string; phoneNumber?: string; selectedSim?: string; status?: string } | null
  const now = new Date().toISOString()
  const database = await db()
  if (body?.deviceId) {
    const result = await database.execute({ sql: 'UPDATE devices SET name = COALESCE(?, name), phone_number = COALESCE(?, phone_number), selected_sim = COALESCE(?, selected_sim), status = COALESCE(?, status), last_seen = ? WHERE id = ? AND account_id = ?', args: [body.name?.trim() || null, body.phoneNumber?.trim() || null, body.selectedSim?.trim() || null, body.status?.trim() || 'ONLINE', now, body.deviceId, account.id] })
    if (result.rowsAffected === 0) return NextResponse.json({ error: 'Device not found.' }, { status: 404, headers })
    return NextResponse.json({ ok: true, deviceId: body.deviceId, lastSeen: now }, { headers })
  }
  const name = body?.name?.trim() ?? ''
  if (name.length < 2) return NextResponse.json({ error: 'name is required.' }, { status: 400, headers })
  const deviceId = id()
  await database.execute({ sql: 'INSERT INTO devices (id, account_id, name, phone_number, selected_sim, status, last_seen, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)', args: [deviceId, account.id, name, body?.phoneNumber?.trim() || null, body?.selectedSim?.trim() || null, 'ONLINE', now, now] })
  return NextResponse.json({ device: { id: deviceId, name, status: 'ONLINE', lastSeen: now } }, { status: 201, headers })
}
