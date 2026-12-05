import { NextResponse } from 'next/server'
import { accountFromApiKey } from '@/lib/api-auth'

export const runtime = 'nodejs'
const cors = { 'access-control-allow-origin': '*', 'access-control-allow-headers': 'x-api-key, authorization', 'access-control-allow-methods': 'GET, OPTIONS' }

export async function OPTIONS() { return new NextResponse(null, { status: 204, headers: cors }) }

export async function GET() {
  const account = await accountFromApiKey()
  if (!account) return NextResponse.json({ error: 'Valid API key required.' }, { status: 401, headers: cors })
  return NextResponse.json({ data: { plan: 'local', status: 'active', deviceLimit: 999999, messageLimit: 999999 } }, { headers: cors })
}
