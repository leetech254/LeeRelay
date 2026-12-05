import type { MetadataRoute } from 'next'
export default function sitemap(): MetadataRoute.Sitemap { const base = process.env.NEXT_PUBLIC_SITE_URL ?? 'https://leetech.xyz'; return ['/', '/account', '/terms', '/privacy'].map(path => ({ url: `${base}${path}`, lastModified: new Date() })) }
