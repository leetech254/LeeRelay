import { createHmac } from 'node:crypto'
import { NextResponse } from 'next/server'
import { accountFromApiKey } from '@/lib/api-auth'
import { db } from '@/lib/db'
import { decryptSecret } from '@/lib/security'

export const runtime = 'nodejs'

export async function POST(_request: Request, { params }: { params: Promise<{ id: string }> }) {
  const account = await accountFromApiKey()
  if (!account) return NextResponse.json({ error: 'Valid Bearer API key required.' }, { status: 401 })
  const { id } = await params
  const database = await db()
  const result = await database.execute({ sql: 'SELECT url, secret_ciphertext FROM webhooks WHERE id = ? AND account_id = ? AND active = 1', args: [id, account.id] })
  const webhook = result.rows[0] as unknown as { url: string; secret_ciphertext: string | null } | undefined
  if (!webhook) return NextResponse.json({ error: 'Active webhook not found.' }, { status: 404 })
  if (!webhook.secret_ciphertext) return NextResponse.json({ error: 'Webhook secret is unavailable; create a new webhook.' }, { status: 409 })
  const payload = JSON.stringify({ id: `evt_test_${Date.now()}`, type: 'webhook.test', createdAt: new Date().toISOString(), account: { id: account.id, email: account.email } })
  const timestamp = Math.floor(Date.now() / 1000).toString()
  const signature = createHmac('sha256', decryptSecret(webhook.secret_ciphertext)).update(`${timestamp}.${payload}`).digest('hex')
  const response = await fetch(webhook.url, { method: 'POST', headers: { 'content-type': 'application/json', 'user-agent': 'LeeRelay-Webhooks/1.0', 'x-leerelay-event': 'webhook.test', 'x-leerelay-timestamp': timestamp, 'x-leerelay-signature': `v1=${signature}` }, body: payload })
  return NextResponse.json({ delivered: response.ok, status: response.status })
}
