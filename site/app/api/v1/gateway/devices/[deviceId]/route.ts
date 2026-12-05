import { NextResponse } from 'next/server'
import { accountFromApiKey } from '@/lib/api-auth'
import { db } from '@/lib/db'

export const runtime = 'nodejs'
const cors = { 'access-control-allow-origin': '*', 'access-control-allow-headers': 'x-api-key, authorization, content-type', 'access-control-allow-methods': 'PATCH, POST, OPTIONS' }

export async function OPTIONS() { return new NextResponse(null, { status: 204, headers: cors }) }

async function accountDevice(deviceId: string) {
  const account = await accountFromApiKey()
  if (!account) return null
  const database = await db()
  const result = await database.execute({ sql: 'SELECT id, name, phone_number, selected_sim, status, last_seen FROM devices WHERE id = ? AND account_id = ?', args: [deviceId, account.id] })
  return { account, database, device: result.rows[0] as unknown as { id: string; name: string; phone_number: string | null; selected_sim: string | null; status: string; last_seen: string | null } | undefined }
}

export async function PATCH(request: Request, { params }: { params: Promise<{ deviceId: string }> }) {
  const { deviceId } = await params
  const found = await accountDevice(deviceId)
  if (!found?.account) return NextResponse.json({ error: 'Valid API key required.' }, { status: 401, headers: cors })
  if (!found.device) return NextResponse.json({ error: 'Device not found.' }, { status: 404, headers: cors })
  const body = await request.json().catch(() => null) as { name?: string; phoneNumber?: string; selectedSim?: string } | null
  await found.database.execute({ sql: 'UPDATE devices SET name = COALESCE(?, name), phone_number = COALESCE(?, phone_number), selected_sim = COALESCE(?, selected_sim), status = \'ONLINE\', last_seen = ? WHERE id = ? AND account_id = ?', args: [body?.name?.trim() || null, body?.phoneNumber?.trim() || null, body?.selectedSim?.trim() || null, new Date().toISOString(), deviceId, found.account.id] })
  return NextResponse.json({ success: true, data: { _id: deviceId, name: body?.name?.trim() || found.device.name } }, { headers: cors })
}

export async function POST(request: Request, { params }: { params: Promise<{ deviceId: string }> }) {
  const { deviceId } = await params
  const found = await accountDevice(deviceId)
  if (!found?.account) return NextResponse.json({ error: 'Valid API key required.' }, { status: 401, headers: cors })
  if (!found.device) return NextResponse.json({ error: 'Device not found.' }, { status: 404, headers: cors })
  const body = await request.json().catch(() => ({})) as { simInfo?: { sims?: Array<{ slotIndex?: number; displayName?: string }> }; selectedSim?: string } | null
  const now = new Date().toISOString()
  const selectedSim = body?.selectedSim?.trim() || (body?.simInfo?.sims?.[0]?.displayName ?? null)
  await found.database.execute({ sql: 'UPDATE devices SET status = ?, selected_sim = COALESCE(?, selected_sim), last_seen = ? WHERE id = ? AND account_id = ?', args: ['ONLINE', selectedSim, now, deviceId, found.account.id] })
  const pending = await found.database.execute({ sql: 'SELECT COUNT(*) AS count FROM messages WHERE account_id = ? AND status = \'QUEUED\' AND (device_id IS NULL OR device_id = ?)', args: [found.account.id, deviceId] })
  const count = Number((pending.rows[0] as unknown as { count: number } | undefined)?.count ?? 0)
  return NextResponse.json({ success: true, fcmTokenUpdated: false, lastHeartbeat: now, name: found.device.name, pendingCount: count, config: {} }, { headers: cors })
}
