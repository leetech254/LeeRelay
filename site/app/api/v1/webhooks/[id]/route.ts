import { NextResponse } from 'next/server'
import { accountFromApiKey } from '@/lib/api-auth'
import { db } from '@/lib/db'

export const runtime = 'nodejs'

export async function DELETE(_request: Request, { params }: { params: Promise<{ id: string }> }) {
  const account = await accountFromApiKey()
  if (!account) return NextResponse.json({ error: 'Valid Bearer API key required.' }, { status: 401 })
  const { id } = await params
  const database = await db()
  await database.execute({ sql: 'DELETE FROM webhooks WHERE id = ? AND account_id = ?', args: [id, account.id] })
  return NextResponse.json({ ok: true })
}
