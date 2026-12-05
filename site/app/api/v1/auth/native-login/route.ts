import { NextResponse } from 'next/server'
import { db } from '@/lib/db'
import { hashPassword, newApiKey, verifyPassword, id, validEmail } from '@/lib/security'

export const runtime = 'nodejs'
const cors = { 'access-control-allow-origin': '*', 'access-control-allow-headers': 'content-type', 'access-control-allow-methods': 'POST, OPTIONS' }

export async function OPTIONS() { return new NextResponse(null, { status: 204, headers: cors }) }

export async function POST(request: Request) {
  const body = await request.json().catch(() => null) as { email?: string; password?: string; deviceName?: string } | null
  const email = body?.email?.trim().toLowerCase() ?? ''
  const password = body?.password ?? ''
  if (!validEmail(email) || !password) return NextResponse.json({ error: 'Email and password are required.' }, { status: 400, headers: cors })
  const database = await db()
  const result = await database.execute({ sql: 'SELECT id, name, email, password_hash FROM accounts WHERE email = ?', args: [email] })
  const account = result.rows[0] as unknown as { id: string; name: string; email: string; password_hash: string } | undefined
  if (!account || !verifyPassword(password, account.password_hash)) return NextResponse.json({ error: 'Invalid email or password.' }, { status: 401, headers: cors })
  const created = newApiKey()
  await database.execute({ sql: 'INSERT INTO api_keys (id, account_id, key_prefix, key_hash, label, created_at) VALUES (?, ?, ?, ?, ?, ?)', args: [id(), account.id, created.prefix, created.hash, body?.deviceName?.trim() ? `Android · ${body.deviceName.trim()}` : 'Android transport', new Date().toISOString()] })
  return NextResponse.json({ data: { apiKey: created.secret, user: { _id: account.id, email: account.email, name: account.name } } }, { status: 201, headers: cors })
}
