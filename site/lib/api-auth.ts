import { headers } from 'next/headers'
import { db } from './db'
import { hashToken } from './security'

export async function accountFromApiKey() {
  const requestHeaders = await headers()
  const authorization = requestHeaders.get('authorization') ?? ''
  const value = authorization.startsWith('Bearer ') ? authorization.slice(7).trim() : requestHeaders.get('x-api-key')?.trim() ?? ''
  if (!value) return null
  const database = await db()
  const result = await database.execute({
    sql: `SELECT a.id, a.name, a.email, k.key_prefix
          FROM api_keys k JOIN accounts a ON a.id = k.account_id
          WHERE k.key_hash = ? AND k.revoked_at IS NULL`,
    args: [hashToken(value)],
  })
  return (result.rows[0] as unknown as { id: string; name: string; email: string; key_prefix: string } | undefined) ?? null
}
