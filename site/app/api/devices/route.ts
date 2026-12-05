import { NextResponse } from 'next/server'
import { currentAccount } from '@/lib/account'
import { db } from '@/lib/db'
import { id } from '@/lib/security'

export const runtime = 'nodejs'

export async function GET() {
  const account = await currentAccount()
  if (!account) return NextResponse.json({ error: 'Authentication required.' }, { status: 401 })
  const database = await db()
  const result = await database.execute({ sql: 'SELECT id, name, phone_number, selected_sim, status, last_seen, created_at FROM devices WHERE account_id = ? ORDER BY created_at DESC', args: [account.id] })
  return NextResponse.json({ devices: result.rows })
}

export async function POST(request: Request) {
  const account = await currentAccount()
  if (!account) return NextResponse.json({ error: 'Authentication required.' }, { status: 401 })
  const body = await request.json().catch(() => null) as { name?: string; phoneNumber?: string; selectedSim?: string } | null
  const name = body?.name?.trim() ?? ''
  if (name.length < 2) return NextResponse.json({ error: 'Device name is required.' }, { status: 400 })
  const device = { id: id(), name, phoneNumber: body?.phoneNumber?.trim() || null, selectedSim: body?.selectedSim?.trim() || null, status: 'PENDING', createdAt: new Date().toISOString() }
  const database = await db()
  await database.execute({ sql: 'INSERT INTO devices (id, account_id, name, phone_number, selected_sim, status, created_at) VALUES (?, ?, ?, ?, ?, ?, ?)', args: [device.id, account.id, device.name, device.phoneNumber, device.selectedSim, device.status, device.createdAt] })
  return NextResponse.json({ device }, { status: 201 })
}
