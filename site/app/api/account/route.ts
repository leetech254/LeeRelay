import { NextResponse } from 'next/server'
import { currentAccount, createSession, clearSession } from '@/lib/account'
import { db } from '@/lib/db'
import { hashPassword, newApiKey, validEmail, verifyPassword, id } from '@/lib/security'

export const runtime = 'nodejs'
export const dynamic = 'force-dynamic'

const noStore = { 'cache-control': 'no-store' }

export async function GET() {
  const account = await currentAccount()
  if (!account) return NextResponse.json({ account: null }, { status: 401, headers: noStore })
  const database = await db()
  const keys = await database.execute({
    sql: 'SELECT id, key_prefix, label, created_at, revoked_at FROM api_keys WHERE account_id = ? ORDER BY created_at DESC',
    args: [account.id],
  })
  return NextResponse.json({ account, apiKeys: keys.rows }, { headers: noStore })
}

export async function POST(request: Request) {
  const body = await request.json().catch(() => null) as { action?: string; name?: string; email?: string; password?: string; label?: string } | null
  const action = body?.action
  const email = body?.email?.trim().toLowerCase()
  const password = body?.password ?? ''
  const name = body?.name?.trim()

  if (action === 'logout') {
    await clearSession()
    return NextResponse.json({ ok: true }, { headers: noStore })
  }

  if (action === 'register') {
    if (!name || name.length < 2 || !email || !validEmail(email) || password.length < 8) {
      return NextResponse.json({ error: 'Provide a name, valid email, and password of at least 8 characters.' }, { status: 400 })
    }
    const database = await db()
    try {
      const accountId = id()
      await database.execute({
        sql: 'INSERT INTO accounts (id, name, email, password_hash, created_at) VALUES (?, ?, ?, ?, ?)',
        args: [accountId, name, email, hashPassword(password), new Date().toISOString()],
      })
      await createSession(accountId)
      return NextResponse.json({ ok: true }, { status: 201, headers: noStore })
    } catch (error) {
      if (String(error).toLowerCase().includes('unique')) return NextResponse.json({ error: 'An account with that email already exists.' }, { status: 409 })
      throw error
    }
  }

  if (action === 'login') {
    if (!email || !password) return NextResponse.json({ error: 'Email and password are required.' }, { status: 400 })
    const database = await db()
    const result = await database.execute({ sql: 'SELECT id, password_hash FROM accounts WHERE email = ?', args: [email] })
    const account = result.rows[0] as unknown as { id: string; password_hash: string } | undefined
    if (!account || !verifyPassword(password, account.password_hash)) return NextResponse.json({ error: 'Invalid email or password.' }, { status: 401 })
    await createSession(account.id)
    return NextResponse.json({ ok: true }, { headers: noStore })
  }

  if (action === 'create_api_key') {
    const account = await currentAccount()
    if (!account) return NextResponse.json({ error: 'Authentication required.' }, { status: 401 })
    const created = newApiKey()
    const database = await db()
    await database.execute({
      sql: 'INSERT INTO api_keys (id, account_id, key_prefix, key_hash, label, created_at) VALUES (?, ?, ?, ?, ?, ?)',
      args: [id(), account.id, created.prefix, created.hash, body?.label?.trim() || 'Default key', new Date().toISOString()],
    })
    return NextResponse.json({ apiKey: created.secret, warning: 'Copy this key now. It is never shown again.' }, { status: 201, headers: noStore })
  }

  return NextResponse.json({ error: 'Unknown action.' }, { status: 400 })
}
