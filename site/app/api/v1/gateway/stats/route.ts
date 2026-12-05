import { NextResponse } from 'next/server'
import { accountFromApiKey } from '@/lib/api-auth'
import { db } from '@/lib/db'

export const runtime = 'nodejs'
const cors = { 'access-control-allow-origin': '*', 'access-control-allow-headers': 'x-api-key, authorization', 'access-control-allow-methods': 'GET, OPTIONS' }

export async function OPTIONS() { return new NextResponse(null, { status: 204, headers: cors }) }

export async function GET() {
  const account = await accountFromApiKey()
  if (!account) return NextResponse.json({ error: 'Valid API key required.' }, { status: 401, headers: cors })
  const database = await db()
  const result = await database.execute({ sql: 'SELECT COUNT(*) AS count FROM messages WHERE account_id = ?', args: [account.id] })
  const count = Number((result.rows[0] as unknown as { count: number } | undefined)?.count ?? 0)
  return NextResponse.json({ data: { totalMessages: count, sentMessages: 0, deliveredMessages: 0, failedMessages: 0 } }, { headers: cors })
}
