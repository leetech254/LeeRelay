import { NextResponse } from 'next/server'
import { currentAccount } from '@/lib/account'
import { db } from '@/lib/db'
import { id } from '@/lib/security'

export const runtime = 'nodejs'
export const dynamic = 'force-dynamic'
const noStore = { 'cache-control': 'no-store' }

type DeviceInput = { deviceId?: string; name?: string; phoneNumber?: string; selectedSim?: string; status?: string }

export async function GET() {
  const account = await currentAccount()
  if (!account) return NextResponse.json({ error: 'Authentication required.' }, { status: 401, headers: noStore })
  const database = await db()
  const result = await database.execute({ sql: 'SELECT id, name, phone_number, selected_sim, status, last_seen, created_at FROM devices WHERE account_id = ? ORDER BY created_at DESC', args: [account.id] })
  return NextResponse.json({ devices: result.rows }, { headers: noStore })
}

export async function POST(request: Request) {
  const account = await currentAccount()
  if (!account) return NextResponse.json({ error: 'Authentication required.' }, { status: 401, headers: noStore })
  const body = await request.json().catch(() => null) as DeviceInput | null
  const name = body?.name?.trim() ?? ''
  const phoneNumber = body?.phoneNumber?.trim() || null
  const selectedSim = body?.selectedSim?.trim() || null
  if (name.length < 2) return NextResponse.json({ error: 'Device name is required.' }, { status: 400, headers: noStore })
  const database = await db()
  const existing = phoneNumber ? await database.execute({ sql: 'SELECT id FROM devices WHERE account_id = ? AND phone_number = ? LIMIT 1', args: [account.id, phoneNumber] }) : { rows: [] }
  const existingId = (existing.rows[0] as unknown as { id: string } | undefined)?.id
  const now = new Date().toISOString()
  if (existingId) {
    await database.execute({ sql: 'UPDATE devices SET name = ?, selected_sim = COALESCE(?, selected_sim), status = ?, last_seen = ? WHERE id = ? AND account_id = ?', args: [name, selectedSim, 'PENDING', now, existingId, account.id] })
    return NextResponse.json({ device: { id: existingId, name, phoneNumber, selectedSim, status: 'PENDING', lastSeen: now }, reused: true }, { headers: noStore })
  }
  const device = { id: id(), name, phoneNumber, selectedSim, status: 'PENDING', createdAt: now }
  await database.execute({ sql: 'INSERT INTO devices (id, account_id, name, phone_number, selected_sim, status, created_at) VALUES (?, ?, ?, ?, ?, ?, ?)', args: [device.id, account.id, device.name, device.phoneNumber, device.selectedSim, device.status, device.createdAt] })
  return NextResponse.json({ device }, { status: 201, headers: noStore })
}

export async function PATCH(request: Request) {
  const account = await currentAccount()
  if (!account) return NextResponse.json({ error: 'Authentication required.' }, { status: 401, headers: noStore })
  const body = await request.json().catch(() => null) as DeviceInput | null
  if (!body?.deviceId) return NextResponse.json({ error: 'deviceId is required.' }, { status: 400, headers: noStore })
  const database = await db()
  const result = await database.execute({ sql: 'UPDATE devices SET name = COALESCE(?, name), phone_number = COALESCE(?, phone_number), selected_sim = COALESCE(?, selected_sim), status = COALESCE(?, status), last_seen = CASE WHEN ? = \'ONLINE\' THEN ? ELSE last_seen END WHERE id = ? AND account_id = ?', args: [body.name?.trim() || null, body.phoneNumber?.trim() || null, body.selectedSim?.trim() || null, body.status?.trim() || null, body.status?.trim() || null, new Date().toISOString(), body.deviceId, account.id] })
  if (result.rowsAffected === 0) return NextResponse.json({ error: 'Device not found.' }, { status: 404, headers: noStore })
  return NextResponse.json({ ok: true, deviceId: body.deviceId }, { headers: noStore })
}

export async function DELETE(request: Request) {
  const account = await currentAccount()
  if (!account) return NextResponse.json({ error: 'Authentication required.' }, { status: 401, headers: noStore })
  const body = await request.json().catch(() => null) as { deviceId?: string } | null
  if (!body?.deviceId) return NextResponse.json({ error: 'deviceId is required.' }, { status: 400, headers: noStore })
  const database = await db()
  const result = await database.execute({ sql: 'DELETE FROM devices WHERE id = ? AND account_id = ?', args: [body.deviceId, account.id] })
  if (result.rowsAffected === 0) return NextResponse.json({ error: 'Device not found.' }, { status: 404, headers: noStore })
  return NextResponse.json({ ok: true, deviceId: body.deviceId }, { headers: noStore })
}
