'use client'

import Link from 'next/link'
import { ChangeEvent, FormEvent, useEffect, useState } from 'react'

type Message = { id: string; recipient: string; body: string; status: string; requested_at: string; error_message: string | null }
type Device = { id: string; name: string; phone_number: string | null; selected_sim: string | null; status: string }

export default function Dashboard() {
  const [recipients, setRecipients] = useState('')
  const [message, setMessage] = useState('')
  const [history, setHistory] = useState<Message[]>([])
  const [devices, setDevices] = useState<Device[]>([])
  const [notice, setNotice] = useState('')
  const [deviceName, setDeviceName] = useState('')

  async function refresh() {
    const [messageResponse, deviceResponse] = await Promise.all([fetch('/api/messages'), fetch('/api/devices')])
    if (messageResponse.ok) setHistory((await messageResponse.json()).messages)
    if (deviceResponse.ok) setDevices((await deviceResponse.json()).devices)
  }
  useEffect(() => { refresh() }, [])

  function importCsv(event: ChangeEvent<HTMLInputElement>) {
    const file = event.target.files?.[0]
    if (!file) return
    const reader = new FileReader()
    reader.onload = () => {
      const values = String(reader.result).split(/[\n,;]+/).map(value => value.replace(/^["']|["']$/g, '').trim()).filter(Boolean)
      setRecipients(existing => [...new Set(`${existing}\n${values.join('\n')}`.split(/[\n,;]+/).map(value => value.trim()).filter(Boolean))].join('\n'))
    }
    reader.readAsText(file)
  }

  async function queueMessages(event: FormEvent) {
    event.preventDefault(); setNotice('')
    const response = await fetch('/api/messages', { method: 'POST', headers: { 'content-type': 'application/json' }, body: JSON.stringify({ recipients: recipients.split(/[\n,;]+/), message }) })
    const data = await response.json()
    setNotice(response.ok ? `Queued ${data.queued} recipient(s) in batch ${data.batchId}.` : (data.error ?? 'Could not queue messages.'))
    if (response.ok) { setRecipients(''); setMessage(''); await refresh() }
  }

  async function addDevice(event: FormEvent) {
    event.preventDefault()
    const response = await fetch('/api/devices', { method: 'POST', headers: { 'content-type': 'application/json' }, body: JSON.stringify({ name: deviceName }) })
    const data = await response.json(); setNotice(response.ok ? 'Device record created. Install LeeRelay on the phone and use the same account locally.' : data.error)
    if (response.ok) { setDeviceName(''); await refresh() }
  }

  return <main className='account-page shell'><div className='console-nav'><Link href='/' className='brand'><span className='brand-mark'>L</span><span>LeeRelay</span></Link><div><Link className='text-link' href='/docs'>API docs</Link><Link className='text-link' href='/account'>Account</Link></div></div><div className='console-header'><div><p className='eyebrow'>WEB CONSOLE</p><h1>Operate your relay.</h1><p className='lede'>Queue messages, organize devices, and inspect durable web history. Sending still requires a connected Android transport.</p></div><span className='status-chip'>TURSO · ONLINE DATA</span></div>{notice && <p className='form-message notice'>{notice}</p>}<div className='console-grid'><section className='console-panel'><p className='eyebrow'>COMPOSE</p><h2>Queue a message</h2><form onSubmit={queueMessages}><textarea className='console-textarea' placeholder='One phone number per line, comma, or semicolon…' value={recipients} onChange={event => setRecipients(event.target.value)} /><div className='file-row'><label className='button secondary'>Import CSV<input type='file' accept='.csv,text/csv' onChange={importCsv} hidden /></label><span>{recipients.split(/[\n,;]+/).map(v => v.trim()).filter(Boolean).length} recipient(s)</span></div><textarea className='console-textarea message-input' placeholder='Write your SMS message…' value={message} onChange={event => setMessage(event.target.value)} /><button className='button primary full'>Queue messages</button></form></section><section className='console-panel'><p className='eyebrow'>DEVICES</p><h2>Phone transports</h2><form onSubmit={addDevice} className='inline-form'><input placeholder='Device name' value={deviceName} onChange={event => setDeviceName(event.target.value)} /><button className='button secondary'>Add</button></form>{devices.length ? devices.map(device => <div className='device-row' key={device.id}><span className='status-dot' /><div><strong>{device.name}</strong><small>{device.phone_number ?? 'Awaiting phone registration'} · {device.selected_sim ?? 'SIM not selected'}</small></div><span className='status-chip'>{device.status}</span></div>) : <p className='empty-copy'>Add the Android phone that will eventually drain this queue.</p>}</section></div><section className='console-panel history-panel'><div className='history-head'><div><p className='eyebrow'>ACTIVITY</p><h2>Message history</h2></div><button className='button secondary' onClick={refresh}>Refresh</button></div>{history.length ? <div className='history-list'>{history.map(item => <div className='history-row' key={item.id}><div><strong>{item.recipient}</strong><small>{item.body}</small></div><span className={`status-chip status-${item.status.toLowerCase()}`}>{item.status}</span></div>)}</div> : <p className='empty-copy'>No web-queued messages yet.</p>}</section><p className='console-footnote'>Web queue status is durable in Turso. The website will not label a message Sent or Delivered until a connected Android transport reports that callback.</p></main>
}
