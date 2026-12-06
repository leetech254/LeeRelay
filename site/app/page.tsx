import type { Metadata } from 'next'
import Link from 'next/link'
import { ArrowRight, BatteryCharging, Download, GitBranch, ShieldCheck, Smartphone, Upload } from 'lucide-react'

export const metadata: Metadata = {
  title: 'LeeRelay — Android SMS Gateway',
  description: 'LeeRelay turns an Android phone and SIM into a local-first SMS gateway using Android SmsManager.',
  alternates: { canonical: '/' },
  openGraph: { title: 'LeeRelay — Android SMS Gateway', description: 'A local-first Android SMS gateway using your phone, SIM, and Android SmsManager.', url: '/', siteName: 'LeeRelay', type: 'website' },
  twitter: { card: 'summary_large_image', title: 'LeeRelay — Android SMS Gateway', description: 'A local-first Android SMS gateway using your phone, SIM, and Android SmsManager.' },
}

const apkUrl = process.env.NEXT_PUBLIC_RELEASE_APK_URL ?? 'https://github.com/leetech254/LeeRelay/releases/download/leerelay-v2.12.0/LeeRelay-v2.12.0-phone-only.apk'
const version = process.env.NEXT_PUBLIC_RELEASE_VERSION ?? '2.12.0'
const checksum = process.env.NEXT_PUBLIC_RELEASE_SHA256 ?? 'fd8c1d1fa91b77f35eaa8545f7f3b116d277ca9ee093ce29db48f19e35a6fabf'

export default function Home() {
  return <main>
    <nav className='nav shell'>
      <Link href='/' className='brand'><span className='brand-mark'>L</span><span>LeeRelay</span></Link>
      <div className='nav-links'><a href='#features'>Features</a><a href='#install'>Install</a><Link href='/docs'>Docs</Link><Link href='/api-docs'>API</Link><Link className='nav-action' href='/account'>Get started</Link><Link className='nav-login' href='/account?mode=login'>Log in</Link></div>
    </nav>
    <section className='hero shell'>
      <div className='hero-copy'>
        <p className='eyebrow'>LOCAL SMS GATEWAY · ANDROID</p>
        <h1>Your phone.<br /><em>Your relay.</em></h1>
        <p className='lede'>LeeRelay turns an Android phone into a dependable SMS gateway. Messages stay on the phone, use its SIM, and send directly through Android SmsManager.</p>
        <div className='actions'><Link className='button primary' href='/account'>Get started <ArrowRight size={18} /></Link><Link className='button secondary' href='/account?mode=login'>Log in</Link><a className='button secondary' href={apkUrl}><Download size={18} /> Download v{version}</a><a className='button secondary' href='https://github.com/leetech254/LeeRelay'><GitBranch size={18} /> View source</a></div>
        <p className='micro'>Free, local-first, and built for a dedicated gateway phone.</p>
      </div>
      <div className='hero-card'>
        <div className='phone-top'><span className='status-dot' /> LeeRelay <span className='live'>LOCAL</span></div>
        <div className='phone-screen'><div className='metric-label'>TODAY</div><div className='metric'>248 <span>messages</span></div><div className='meter'><span /></div><div className='phone-row'><span>SIM 1 · Safaricom</span><strong>Ready</strong></div><div className='phone-row'><span>Queue pacing</span><strong>5 sec</strong></div><div className='phone-row'><span>History</span><strong>Live</strong></div></div>
      </div>
    </section>
    <section className='proof shell'><span>DIRECT SMSMANAGER</span><span>SIM-AWARE</span><span>CSV BULK SEND</span><span>LOCAL SQLITE</span><span>NO API KEY REQUIRED ON PHONE</span></section>
    <section id='features' className='section shell'><p className='eyebrow'>BUILT FOR REAL PHONES</p><h2>Simple on the surface.<br />Thoughtful underneath.</h2><div className='feature-grid'>
      <Feature icon={<Smartphone />} title='Phone-first by design' text='The Android app stores account, device, queue, and history locally. No browser pairing is needed to send.' />
      <Feature icon={<Upload />} title='Bulk without the freeze' text='Import CSV numbers, queue 1,000+ recipients, pace sends, and keep each recipient’s status in history.' />
      <Feature icon={<ShieldCheck />} title='Honest delivery states' text='Sent, delivered, failed, and delivery failed are shown only from Android callbacks—not optimistic guesses.' />
      <Feature icon={<BatteryCharging />} title='Built to keep working' text='WorkManager continues queued sending after you leave Compose. Exempt a dedicated phone from aggressive battery optimization.' />
    </div></section>
    <section id='install' className='download shell'><div><p className='eyebrow'>LATEST RELEASE</p><h2>Put LeeRelay on a phone in minutes.</h2><p>Download the APK, enable installation from your chosen source, grant SMS permissions, choose a SIM, and send a test message.</p></div><div className='download-panel'><div className='version'>LeeRelay <strong>v{version}</strong></div><a className='button primary full' href={apkUrl}><Download size={18} /> Download APK</a><p className='checksum'>SHA-256<br /><code>{checksum}</code></p><a className='text-link' href='https://github.com/leetech254/LeeRelay/releases/tag/leerelay-v2.12.0'>Release notes <ArrowRight size={15} /></a></div></section>
    <section className='faq shell'><div><p className='eyebrow'>GOOD TO KNOW</p><h2>Local means local.</h2></div><div className='faq-list'><p><strong>Does the website send my SMS?</strong><br />The website can queue and organize work in Turso. Carrier sending still happens on your connected Android phone through its selected SIM.</p><p><strong>Can I close the compose screen?</strong><br />Yes. Once queued, WorkManager drains the phone-local queue independently. Android battery restrictions can still delay background work.</p><p><strong>Want the full integration guide?</strong><br /><Link className='text-link' href='/docs'>Read the LeeRelay API and webhook docs <ArrowRight size={15} /></Link></p></div></section>
    <footer className='footer shell'><span className='brand'><span className='brand-mark small'>L</span> LeeRelay</span><span>Local SMS, made practical.</span><div><Link href='/terms'>Terms</Link><Link href='/privacy'>Privacy</Link><a href='https://relay.leetec.xyz'>relay.leetec.xyz</a></div></footer>
  </main>
}

function Feature({ icon, title, text }: { icon: React.ReactNode; title: string; text: string }) { return <article className='feature'><div className='feature-icon'>{icon}</div><h3>{title}</h3><p>{text}</p></article> }
