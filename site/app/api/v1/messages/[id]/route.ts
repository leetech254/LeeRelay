import { NextResponse } from 'next/server'
import { accountFromApiKey } from '@/lib/api-auth'
import { db } from '@/lib/db'

export const runtime = 'nodejs'
const headers = { 'access-control-allow-origin': '*', 'access-control-allow-headers': 'authorization, content-type', 'access-control-allow-methods': 'PATCH, OPTIONS' }

export async function OPTIONS() { return new NextResponse(null, { status: 204, headers }) }

export async function PATCH(request: Request, { params }: { params: Promise<{ id: string }> }) {
  const account = await accountFromApiKey()
  if (!account) return NextResponse.json({ error: 'Valid Bearer API key required.' }, { status: 401, headers })
  const { id } = await params
  const body = await request.json().catch(() => null) as { status?: string; errorMessage?: string } | null
  const status = body?.status?.toUpperCase() ?? ''
  if (!['SENT', 'DELIVERED', 'FAILED', 'DELIVERY_FAILED'].includes(status)) return NextResponse.json({ error: 'status must be SENT, DELIVERED, FAILED, or DELIVERY_FAILED.' }, { status: 400, headers })
  const now = new Date().toISOString()
  const database = await db()
  const result = await database.execute({ sql: `UPDATE messages SET status = ?, sent_at = CASE WHEN ? = 'SENT' THEN COALESCE(sent_at, ?) ELSE sent_at END, delivered_at = CASE WHEN ? = 'DELIVERED' THEN COALESCE(delivered_at, ?) ELSE delivered_at END, error_message = ? WHERE id = ? AND account_id = ?`, args: [status, status, now, status, now, body?.errorMessage || null, id, account.id] })
  if (result.rowsAffected === 0) return NextResponse.json({ error: 'Message not found.' }, { status: 404, headers })
  return NextResponse.json({ ok: true, id, status }, { headers })
}
