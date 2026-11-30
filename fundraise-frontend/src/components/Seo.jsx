import { useEffect } from 'react'
import { getSeoForPath, SITE_URL, SITE_NAME } from '../lib/seo'

function setMeta(attribute, key, content) {
  let element = document.head.querySelector(`meta[${attribute}="${key}"]`)
  if (!content) {
    if (element) element.remove()
    return
  }
  if (!element) {
    element = document.createElement('meta')
    element.setAttribute(attribute, key)
    document.head.appendChild(element)
  }
  element.setAttribute('content', content)
}

function setCanonical(href) {
  let link = document.head.querySelector('link[rel="canonical"]')
  if (!link) {
    link = document.createElement('link')
    link.setAttribute('rel', 'canonical')
    document.head.appendChild(link)
  }
  link.setAttribute('href', href)
}

function setStructuredData(jsonLd) {
  const existing = document.getElementById('page-jsonld')
  if (existing) existing.remove()
  if (!jsonLd) return

  const script = document.createElement('script')
  script.type = 'application/ld+json'
  script.id = 'page-jsonld'
  script.textContent = JSON.stringify(jsonLd)
  document.head.appendChild(script)
}

function breadcrumbJsonLd(breadcrumbs) {
  if (!breadcrumbs || breadcrumbs.length === 0) return null
  const items = [{ name: 'Home', path: '/' }, ...breadcrumbs]
  return {
    '@context': 'https://schema.org',
    '@type': 'BreadcrumbList',
    itemListElement: items.map((item, index) => ({
      '@type': 'ListItem',
      position: index + 1,
      name: item.name,
      item: SITE_URL + (item.path || ''),
    })),
  }
}

export default function Seo({ pathname }) {
  useEffect(() => {
    const meta = getSeoForPath(pathname)
    const canonical = SITE_URL + (pathname === '/' ? '/' : pathname)

    document.title = meta.title
    setMeta('name', 'description', meta.description)
    setMeta('name', 'robots', meta.noindex ? 'noindex, nofollow' : 'index, follow')
    setMeta('property', 'og:title', meta.title)
    setMeta('property', 'og:description', meta.description)
    setMeta('property', 'og:url', canonical)
    setMeta('property', 'og:site_name', SITE_NAME)
    setMeta('name', 'twitter:title', meta.title)
    setMeta('name', 'twitter:description', meta.description)
    setCanonical(canonical)
    setStructuredData(meta.jsonLd || breadcrumbJsonLd(meta.breadcrumbs))

    return () => setStructuredData(null)
  }, [pathname])

  return null
}
