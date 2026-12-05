'use client'

import Link from 'next/link'
import { FormEvent, useEffect, useState } from 'react'

export default function AccountPage() {
  const [mode, setMode] = useState<'login' | 'register'>('register')
  const [form, setForm] = useState({ name: '', email: '', password: '' })
  const [message, setMessage] = useState('')
  const [account, setAccount] = useState<{ name: string; email: string } | null>(null)
  const [keys, setKeys] = useState<Array<{ id: string; key_prefix: string; label: string; revoked_at: string | null }>>([])

  async function load() {
    const response = await fetch('/api/account')
    if (response.ok) { const data = await response.json(); setAccount(data.account); setKeys(data.apiKeys ?? []) }
  }
  useEffect(() => { load() }, [])

  async function submit(event: FormEvent) {
    event.preventDefault(); setMessage('')
    const response = await fetch('/api/account', { method: 'POST', headers: { 'content-type': 'application/json' }, body: JSON.stringify({ ...form, action: mode }) })
    const data = await response.json()
    if (!response.ok) return setMessage(data.error ?? 'Something went wrong.')
    setMessage(mode === 'register' ? 'Account created.' : 'Signed in.')
    await load()
  }

  async function logout() { await fetch('/api/account', { method: 'POST', headers: { 'content-type': 'application/json' }, body: JSON.stringify({ action: 'logout' }) }); setAccount(null) }
  async function createKey() {
    const response = await fetch('/api/account', { method: 'POST', headers: { 'content-type': 'application/json' }, body: JSON.stringify({ action: 'create_api_key', label: 'LeeRelay integration' }) })
    const data = await response.json()
    setMessage(response.ok ? `Copy this API key now: ${data.apiKey}` : (data.error ?? 'Could not create API key.'))
    if (response.ok) await load()
  }

  return <main className='account-page shell'><Link href='/' className='brand'><span className='brand-mark'>L</span><span>LeeRelay</span></Link><div className='account-card'>{account ? <><p className='eyebrow'>ACCOUNT</p><h1>Hi, {account.name}.</h1><p className='lede'>Your website account is ready. The Android app remains local-first; this account does not replace the phone’s local SMS store.</p><div className='key-box'><strong>API integrations</strong><span>{keys.filter(key => !key.revoked_at).length} active key(s)</span><button className='button primary full' onClick={createKey}>Create API key</button>{keys.map(key => <small key={key.id}>{key.key_prefix}… · {key.revoked_at ? 'revoked' : key.label}</small>)}</div>{message && <p className='form-message'>{message}</p>}<button className='button secondary' onClick={logout}>Sign out</button></> : <><p className='eyebrow'>{mode === 'register' ? 'CREATE ACCOUNT' : 'SIGN IN'}</p><h1>{mode === 'register' ? 'Your LeeRelay account.' : 'Welcome back.'}</h1><form onSubmit={submit}>{mode === 'register' && <input placeholder='Name' value={form.name} onChange={e => setForm({ ...form, name: e.target.value })} />}<input type='email' placeholder='Email' value={form.email} onChange={e => setForm({ ...form, email: e.target.value })} /><input type='password' placeholder='Password · 8 characters minimum' value={form.password} onChange={e => setForm({ ...form, password: e.target.value })} /><button className='button primary full'>{mode === 'register' ? 'Create account' : 'Sign in'}</button></form>{message && <p className='form-message'>{message}</p>}<button className='switch' onClick={() => { setMode(mode === 'register' ? 'login' : 'register'); setMessage('') }}>{mode === 'register' ? 'Already have an account? Sign in' : 'Need an account? Create one'}</button></>}</div></main>
}
