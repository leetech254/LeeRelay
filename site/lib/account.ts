import { cookies } from 'next/headers'
import { db } from './db'
import { hashToken, sessionExpiry, token } from './security'

const COOKIE = 'leerelay_session'
const SESSION_SECONDS = 60 * 60 * 24 * 30

function sessionCookieOptions() {
  return {
    httpOnly: true,
    secure: process.env.NODE_ENV !== 'development',
    sameSite: 'lax' as const,
    path: '/',
    maxAge: SESSION_SECONDS,
    expires: new Date(Date.now() + SESSION_SECONDS * 1000),
  }
}

export async function createSession(accountId: string) {
  const raw = token()
  const database = await db()
  await database.execute({
    sql: 'INSERT INTO sessions (token_hash, account_id, expires_at, created_at) VALUES (?, ?, ?, ?)',
    args: [hashToken(raw), accountId, sessionExpiry(), new Date().toISOString()],
  })
  const jar = await cookies()
  jar.set(COOKIE, raw, sessionCookieOptions())
}

export async function currentAccount() {
  const jar = await cookies()
  const raw = jar.get(COOKIE)?.value
  if (!raw) return null
  const database = await db()
  const result = await database.execute({
    sql: `SELECT a.id, a.name, a.email, a.created_at
          FROM sessions s JOIN accounts a ON a.id = s.account_id
          WHERE s.token_hash = ? AND s.expires_at > ?`,
    args: [hashToken(raw), new Date().toISOString()],
  })
  return (result.rows[0] as unknown as { id: string; name: string; email: string; created_at: string } | undefined) ?? null
}

export async function clearSession() {
  const jar = await cookies()
  const raw = jar.get(COOKIE)?.value
  if (raw) {
    const database = await db()
    await database.execute({ sql: 'DELETE FROM sessions WHERE token_hash = ?', args: [hashToken(raw)] })
  }
  jar.set(COOKIE, '', { ...sessionCookieOptions(), maxAge: 0, expires: new Date(0) })
}
