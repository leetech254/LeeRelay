import { NextResponse } from 'next/server'
import { accountFromApiKey } from '@/lib/api-auth'
import { db } from '@/lib/db'

export const runtime = 'nodejs'
const cors = { 'access-control-allow-origin': '*', 'access-control-allow-headers': 'x-api-key, authorization, content-type', 'access-control-allow-methods': 'PATCH, OPTIONS' }

export async function OPTIONS() { return new NextResponse(null, { status: 204, headers: cors }) }

export async function PATCH(request: Request, { params }: { params: Promise<{ deviceId: string }> }) {
  const account = await accountFromApiKey()
  if (!account) return NextResponse.json({ error: 'Valid API key required.' }, { status: 401, headers: cors })
  const { deviceId } = await params
  const body = await request.json().catch(() => null) as { smsId?: string; status?: string; errorMessage?: string; sentAtInMillis?: number; deliveredAtInMillis?: number; failedAtInMillis?: number } | null
  const status = body?.status?.toUpperCase() ?? ''
  if (!body?.smsId || !['SENT', 'DELIVERED', 'FAILED', 'DELIVERY_FAILED'].includes(status)) return NextResponse.json({ error: 'smsId and a valid status are required.' }, { status: 400, headers: cors })
  const now = new Date().toISOString()
  const database = await db()
  const result = await database.execute({ sql: `UPDATE messages SET status = ?, sent_at = CASE WHEN ? = 'SENT' THEN COALESCE(sent_at, ?) ELSE sent_at END, delivered_at = CASE WHEN ? = 'DELIVERED' THEN COALESCE(delivered_at, ?) ELSE delivered_at END, error_message = ? WHERE id = ? AND account_id = ? AND (device_id = ? OR device_id IS NULL)`, args: [status, status, now, status, now, body.errorMessage || null, body.smsId, account.id, deviceId] })
  if (result.rowsAffected === 0) return NextResponse.json({ error: 'Message not found for this device.' }, { status: 404, headers: cors })
  return NextResponse.json({ success: true, id: body.smsId, status }, { headers: cors })
}
