'use client'

import Link from 'next/link'
import { FormEvent, useEffect, useState } from 'react'

export default function AccountPage() {
  const [mode, setMode] = useState<'login' | 'register'>('register')
  const [form, setForm] = useState({ name: '', email: '', password: '' })
  const [message, setMessage] = useState('')
  const [account, setAccount] = useState<{ name: string; email: string } | null>(null)

  async function load() {
    const response = await fetch('/api/account', { cache: 'no-store', credentials: 'same-origin' })
    if (response.ok) setAccount((await response.json()).account)
  }
  useEffect(() => { if (new URLSearchParams(window.location.search).get('mode') === 'login') setMode('login'); load() }, [])

  async function submit(event: FormEvent) {
    event.preventDefault(); setMessage('')
    const response = await fetch('/api/account', { method: 'POST', credentials: 'same-origin', headers: { 'content-type': 'application/json' }, body: JSON.stringify({ ...form, action: mode }) })
    const data = await response.json().catch(() => ({}))
    if (!response.ok) return setMessage(data.error ?? 'Something went wrong.')
    window.location.assign('/dashboard')
  }

  async function logout() {
    await fetch('/api/account', { method: 'POST', credentials: 'same-origin', headers: { 'content-type': 'application/json' }, body: JSON.stringify({ action: 'logout' }) })
    setAccount(null)
  }

  return <main className='account-page shell'><Link href='/' className='brand'><span className='brand-mark'>L</span><span>LeeRelay</span></Link><div className='account-card'>{account ? <><p className='eyebrow'>ACCOUNT READY</p><h1>Welcome back, {account.name}.</h1><p className='lede'>Your account is connected to Turso. Manage API keys, Android devices, queues, and message history from the relay dashboard.</p><Link className='button primary full' href='/dashboard'>Open relay dashboard</Link><button className='button secondary' onClick={logout}>Sign out</button></> : <><p className='eyebrow'>{mode === 'register' ? 'CREATE ACCOUNT' : 'SIGN IN'}</p><h1>{mode === 'register' ? 'Your LeeRelay account.' : 'Welcome back.'}</h1><p className='lede'>{mode === 'register' ? 'Create your account, then go straight to the relay dashboard.' : 'Sign in and continue directly to your relay dashboard.'}</p><form onSubmit={submit}>{mode === 'register' && <input placeholder='Name' value={form.name} onChange={e => setForm({ ...form, name: e.target.value })} />}<input type='email' placeholder='Email' value={form.email} onChange={e => setForm({ ...form, email: e.target.value })} /><input type='password' placeholder='Password · 8 characters minimum' value={form.password} onChange={e => setForm({ ...form, password: e.target.value })} /><button className='button primary full'>{mode === 'register' ? 'Create account' : 'Sign in'}</button></form>{message && <p className='form-message error'>{message}</p>}<button className='switch' onClick={() => { setMode(mode === 'register' ? 'login' : 'register'); setMessage('') }}>{mode === 'register' ? 'Already have an account? Sign in' : 'Need an account? Create one'}</button></>}</div></main>
}
