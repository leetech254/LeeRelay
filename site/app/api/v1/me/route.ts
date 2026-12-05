import { NextResponse } from 'next/server'
import { headers } from 'next/headers'
import { db } from '@/lib/db'
import { hashToken } from '@/lib/security'

export const runtime = 'nodejs'

export async function GET() {
  const authorization = (await headers()).get('authorization') ?? ''
  const value = authorization.startsWith('Bearer ') ? authorization.slice(7).trim() : ''
  if (!value) return NextResponse.json({ error: 'Bearer API key required.' }, { status: 401 })
  const database = await db()
  const result = await database.execute({
    sql: `SELECT a.id, a.name, a.email, k.key_prefix
          FROM api_keys k JOIN accounts a ON a.id = k.account_id
          WHERE k.key_hash = ? AND k.revoked_at IS NULL`,
    args: [hashToken(value)],
  })
  const account = result.rows[0]
  if (!account) return NextResponse.json({ error: 'Invalid or revoked API key.' }, { status: 401 })
  return NextResponse.json({ account })
}
