import type { Metadata } from 'next'
import './globals.css'

export const metadata: Metadata = {
  metadataBase: new URL(process.env.NEXT_PUBLIC_SITE_URL ?? 'https://relay.leetec.xyz'),
  title: { default: 'LeeRelay — Your phone. Your relay.', template: '%s · LeeRelay' },
  description: 'A local-first Android SMS gateway using your phone, your SIM, and direct Android SmsManager sending.',
  openGraph: { title: 'LeeRelay — Your phone. Your relay.', description: 'A practical local SMS gateway for Android.', type: 'website' },
  icons: { icon: '/icon.svg', shortcut: '/icon.svg', apple: '/icon.svg' },
  manifest: '/site.webmanifest',
}

export default function RootLayout({ children }: Readonly<{ children: React.ReactNode }>) { return <html lang='en'><body>{children}</body></html> }
