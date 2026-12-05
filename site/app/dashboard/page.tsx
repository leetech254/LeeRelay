'use client'

import Link from 'next/link'
import { ChangeEvent, FormEvent, useEffect, useMemo, useState } from 'react'

type Message = { id: string; recipient: string; body: string; status: string; requested_at: string; error_message: string | null }
type Device = { id: string; name: string; phone_number: string | null; selected_sim: string | null; status: string; last_seen: string | null }
type ApiKey = { id: string; key_prefix: string; label: string; revoked_at: string | null }
type ApiData = { error?: string; messages?: Message[]; devices?: Device[]; apiKeys?: ApiKey[]; apiKey?: string; warning?: string; queued?: number; batchId?: string }
const statuses = ['ALL', 'QUEUED', 'SENT', 'DELIVERED', 'FAILED', 'DELIVERY_FAILED']

export default function Dashboard() {
  const [recipients, setRecipients] = useState('')
  const [message, setMessage] = useState('')
  const [history, setHistory] = useState<Message[]>([])
  const [devices, setDevices] = useState<Device[]>([])
  const [keys, setKeys] = useState<ApiKey[]>([])
  const [notice, setNotice] = useState('')
  const [deviceName, setDeviceName] = useState('')
  const [phoneNumber, setPhoneNumber] = useState('')
  const [selectedSim, setSelectedSim] = useState('')
  const [filter, setFilter] = useState('ALL')
  const [authenticated, setAuthenticated] = useState<boolean | null>(null)
  const [lastUpdated, setLastUpdated] = useState('')
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')

  async function readResponse(response: Response): Promise<ApiData> {
    const data = await response.json().catch(() => ({})) as ApiData
    if (!response.ok) throw new Error(data.error ?? `Request failed (${response.status})`)
    return data
  }

  async function refresh() {
    try {
      setError('')
      const [messageResponse, deviceResponse, accountResponse] = await Promise.all([fetch('/api/messages', { cache: 'no-store', credentials: 'same-origin' }), fetch('/api/devices', { cache: 'no-store', credentials: 'same-origin' }), fetch('/api/account', { cache: 'no-store', credentials: 'same-origin' })])
      if ([messageResponse, deviceResponse, accountResponse].some(response => response.status === 401)) { setAuthenticated(false); return }
      const [messages, deviceData, accountData] = await Promise.all([readResponse(messageResponse), readResponse(deviceResponse), readResponse(accountResponse)])
      setHistory(messages.messages ?? [])
      setDevices(deviceData.devices ?? [])
      setKeys(accountData.apiKeys ?? [])
      setAuthenticated(true)
      setLastUpdated(new Date().toLocaleTimeString())
    } catch (refreshError) {
      setAuthenticated(true)
      setError(refreshError instanceof Error ? refreshError.message : 'Could not connect to the LeeRelay database.')
    } finally {
      setLoading(false)
    }
  }
  useEffect(() => { refresh(); const timer = window.setInterval(refresh, 10000); return () => window.clearInterval(timer) }, [])

  function importCsv(event: ChangeEvent<HTMLInputElement>) {
    const file = event.target.files?.[0]
    if (!file) return
    const reader = new FileReader()
    reader.onload = () => {
      const values = String(reader.result).split(/[\n,;]+/).map(value => value.replace(/^['"]|['"]$/g, '').trim()).filter(Boolean)
      setRecipients(existing => [...new Set(`${existing}\n${values.join('\n')}`.split(/[\n,;]+/).map(value => value.trim()).filter(Boolean))].join('\n'))
    }
    reader.readAsText(file)
  }

  async function queueMessages(event: FormEvent) {
    event.preventDefault(); setNotice('')
    try {
      const response = await fetch('/api/messages', { method: 'POST', credentials: 'same-origin', headers: { 'content-type': 'application/json' }, body: JSON.stringify({ recipients: recipients.split(/[\n,;]+/), message }) })
      const data = await readResponse(response)
      setNotice(`Queued ${data.queued} recipient(s) in batch ${data.batchId}.`)
      if (response.ok) { setRecipients(''); setMessage(''); await refresh() }
    } catch (queueError) {
      setNotice(queueError instanceof Error ? queueError.message : 'Could not queue messages.')
    }
    return
  }

  async function addDevice(event: FormEvent) {
    event.preventDefault()
    try {
      const response = await fetch('/api/devices', { method: 'POST', credentials: 'same-origin', headers: { 'content-type': 'application/json' }, body: JSON.stringify({ name: deviceName, phoneNumber, selectedSim }) })
      await readResponse(response)
      setNotice('Device record created. Install LeeRelay on the phone and use the same account locally.')
      setDeviceName('')
      setPhoneNumber('')
      setSelectedSim('')
      await refresh()
    } catch (deviceError) {
      setNotice(deviceError instanceof Error ? deviceError.message : 'Could not create the device record.')
    }
  }

  async function removeDevice(deviceId: string, deviceName: string) {
    if (!window.confirm(`Remove ${deviceName} from this relay account?`)) return
    try {
      const response = await fetch('/api/devices', { method: 'DELETE', credentials: 'same-origin', headers: { 'content-type': 'application/json' }, body: JSON.stringify({ deviceId }) })
      await readResponse(response)
      setNotice('Device removed from this account. The Android app will stop reporting to this record.')
      await refresh()
    } catch (deviceError) { setNotice(deviceError instanceof Error ? deviceError.message : 'Could not remove the device.') }
  }

  async function createKey() {
    try {
      const response = await fetch('/api/account', { method: 'POST', credentials: 'same-origin', headers: { 'content-type': 'application/json' }, body: JSON.stringify({ action: 'create_api_key', label: 'LeeRelay dashboard integration' }) })
      const data = await readResponse(response)
      setNotice(`Copy this API key now: ${data.apiKey}`)
      await refresh()
    } catch (keyError) { setNotice(keyError instanceof Error ? keyError.message : 'Could not create API key.') }
  }

  async function revokeKey(keyId: string) {
    try {
      const response = await fetch(`/api/account/keys/${keyId}`, { method: 'DELETE', credentials: 'same-origin' })
      await readResponse(response)
      setNotice('API key revoked.')
      await refresh()
    } catch (keyError) { setNotice(keyError instanceof Error ? keyError.message : 'Could not revoke API key.') }
  }

  const counts = useMemo(() => statuses.reduce<Record<string, number>>((result, status) => { result[status] = status === 'ALL' ? history.length : history.filter(item => item.status === status).length; return result }, {}), [history])
  const visibleHistory = filter === 'ALL' ? history : history.filter(item => item.status === filter)
  function exportCsv() {
    const escape = (value: string) => `"${value.replaceAll('"', '""')}"`
    const csv = ['recipient,message,status,requested_at,error', ...visibleHistory.map(item => [item.recipient, item.body, item.status, item.requested_at, item.error_message ?? ''].map(escape).join(','))].join('\n')
    const link = document.createElement('a'); link.href = URL.createObjectURL(new Blob([csv], { type: 'text/csv' })); link.download = `leerelay-history-${new Date().toISOString().slice(0, 10)}.csv`; link.click(); URL.revokeObjectURL(link.href)
  }

  return <main className='account-page shell'><div className='console-nav'><Link href='/' className='brand'><span className='brand-mark'>L</span><span>LeeRelay</span></Link><div><Link className='text-link' href='/api-docs'>API docs</Link><Link className='text-link' href='/account'>Account</Link></div></div>{loading && authenticated === null ? <section className='account-card console-auth-wall'><p className='eyebrow'>CONNECTING</p><h1>Opening your relay console.</h1><p className='lede'>Checking your account and Turso-backed queue.</p></section> : authenticated === false ? <section className='account-card console-auth-wall'><p className='eyebrow'>SIGN IN REQUIRED</p><h1>Open your relay console.</h1><p className='lede'>Sign in to queue messages, manage devices, and inspect Turso-backed history.</p><Link className='button primary' href='/account'>Go to account</Link></section> : <><div className='console-header'><div><p className='eyebrow'>WEB CONSOLE</p><h1>Operate your relay.</h1><p className='lede'>Queue messages, organize devices, and inspect durable web history. Auto-refresh is on{lastUpdated ? ` · updated ${lastUpdated}` : ''}.</p></div><span className={`status-chip ${error ? 'status-failed' : ''}`}>{error ? 'TURSO · CONNECTION ISSUE' : 'TURSO · ONLINE DATA'}</span></div>{error && <div className='form-message error'>Database connection problem: {error} <button className='text-link inline-button' onClick={refresh}>Retry</button></div>}{notice && <p className='form-message notice'>{notice}</p>}<div className='metric-grid'>{statuses.slice(0, 5).map(status => <button key={status} className={`metric-card ${filter === status ? 'metric-selected' : ''}`} onClick={() => setFilter(status)}><span>{status === 'ALL' ? 'TOTAL' : status}</span><strong>{counts[status]}</strong></button>)}</div><div className='console-grid'><section className='console-panel'><p className='eyebrow'>COMPOSE</p><h2>Queue a message</h2><form onSubmit={queueMessages}><textarea className='console-textarea' placeholder='One phone number per line, comma, or semicolon…' value={recipients} onChange={event => setRecipients(event.target.value)} /><div className='file-row'><label className='button secondary'>Import CSV<input type='file' accept='.csv,text/csv' onChange={importCsv} hidden /></label><span>{recipients.split(/[\n,;]+/).map(v => v.trim()).filter(Boolean).length} recipient(s)</span></div><textarea className='console-textarea message-input' placeholder='Write your SMS message…' value={message} onChange={event => setMessage(event.target.value)} /><button className='button primary full'>Queue messages</button></form></section><section className='console-panel'><p className='eyebrow'>DEVICES</p><h2>Phone transports</h2><form onSubmit={addDevice} className='device-form'><input placeholder='Device name' value={deviceName} onChange={event => setDeviceName(event.target.value)} /><input placeholder='Phone number (optional)' value={phoneNumber} onChange={event => setPhoneNumber(event.target.value)} /><input placeholder='SIM slot (optional)' value={selectedSim} onChange={event => setSelectedSim(event.target.value)} /><button className='button secondary'>Add device</button></form>{devices.length ? devices.map(device => <div className='device-row' key={device.id}><span className={`status-dot ${device.status === 'ONLINE' ? 'status-online' : ''}`} /><div><strong>{device.name}</strong><small>{device.phone_number ?? 'Awaiting phone registration'} · {device.selected_sim ?? 'SIM not selected'}{device.last_seen ? ` · last seen ${new Date(device.last_seen).toLocaleString()}` : ''}</small></div><span className='status-chip'>{device.status}</span><button className='device-remove' onClick={() => removeDevice(device.id, device.name)}>Remove</button></div>) : <p className='empty-copy'>Add the Android phone that will drain this queue. After the app sends its first heartbeat, this record changes to ONLINE.</p>}</section><section className='console-panel integration-panel'><p className='eyebrow'>INTEGRATIONS</p><h2>API access</h2><p className='empty-copy'>Create and revoke remote API keys here. A new secret is shown only once.</p><button className='button secondary' onClick={createKey}>Create API key</button>{keys.length ? <div className='key-list'>{keys.map(key => <div className='key-row' key={key.id}><span><strong>{key.key_prefix}…</strong><small>{key.revoked_at ? 'Revoked' : key.label}</small></span>{!key.revoked_at && <button className='text-link' onClick={() => revokeKey(key.id)}>Revoke</button>}</div>)}</div> : <p className='empty-copy'>No API keys yet.</p>}</section></div><section className='console-panel history-panel'><div className='history-head'><div><p className='eyebrow'>ACTIVITY</p><h2>Message history</h2></div><div className='history-actions'><button className='button secondary' onClick={exportCsv}>Export CSV</button><button className='button secondary' onClick={refresh}>Refresh</button></div></div><div className='filter-row'>{statuses.map(status => <button key={status} className={filter === status ? 'filter-active' : ''} onClick={() => setFilter(status)}>{status}</button>)}</div>{visibleHistory.length ? <div className='history-list'>{visibleHistory.map(item => <div className='history-row' key={item.id}><div><strong>{item.recipient}</strong><small>{item.body}{item.error_message ? ` · ${item.error_message}` : ''}</small></div><span className={`status-chip status-${item.status.toLowerCase()}`}>{item.status}</span></div>)}</div> : <p className='empty-copy'>No messages match this filter.</p>}</section><p className='console-footnote'>Web queue status is durable in Turso. The website will not label a message Sent or Delivered until a connected Android transport reports that callback.</p></>}</main>
}
