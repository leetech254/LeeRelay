import type { MetadataRoute } from 'next'

export default function sitemap(): MetadataRoute.Sitemap {
  const base = process.env.NEXT_PUBLIC_SITE_URL ?? 'https://relay.leetec.xyz'
  return ['/', '/docs', '/api-docs', '/terms', '/privacy'].map(path => ({
    url: new URL(path, base).toString(),
    lastModified: new Date(),
  }))
}
