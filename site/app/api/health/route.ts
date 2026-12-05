import { NextResponse } from 'next/server'
import { currentAccount } from '@/lib/account'
import { db } from '@/lib/db'

export const runtime = 'nodejs'

export async function GET() {
  try {
    const account = await currentAccount()
    if (!account) return NextResponse.json({ ok: false, error: 'Authentication required.' }, { status: 401 })
    const database = await db()
    await database.execute('SELECT 1 AS ok')
    return NextResponse.json({ ok: true, database: 'turso', accountId: account.id, checkedAt: new Date().toISOString() }, { headers: { 'cache-control': 'no-store' } })
  } catch (error) {
    console.error('LeeRelay health check failed', error)
    return NextResponse.json({ ok: false, error: 'Database connection or schema initialization failed.' }, { status: 503, headers: { 'cache-control': 'no-store' } })
  }
}
