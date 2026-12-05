import { NextResponse } from 'next/server'
import { currentAccount } from '@/lib/account'
import { db } from '@/lib/db'

export const runtime = 'nodejs'

export async function DELETE(_request: Request, { params }: { params: Promise<{ id: string }> }) {
  const account = await currentAccount()
  if (!account) return NextResponse.json({ error: 'Authentication required.' }, { status: 401 })
  const { id } = await params
  const database = await db()
  await database.execute({
    sql: 'UPDATE api_keys SET revoked_at = ? WHERE id = ? AND account_id = ? AND revoked_at IS NULL',
    args: [new Date().toISOString(), id, account.id],
  })
  return NextResponse.json({ ok: true })
}
