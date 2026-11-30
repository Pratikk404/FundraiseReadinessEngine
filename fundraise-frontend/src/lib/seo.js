import { faqs } from './faqs'

export const SITE_URL = (import.meta.env.VITE_SITE_URL || 'https://fundraise-frontend.vercel.app').replace(/\/$/, '')
export const SITE_NAME = 'FundraiseReady'

const defaultDescription =
  'FundraiseReady scores your startup against the cap table, DPIIT, ESOP, share structure, and valuation checks investors run during diligence.'

const faqJsonLd = {
  '@context': 'https://schema.org',
  '@type': 'FAQPage',
  mainEntity: faqs.map((faq) => ({
    '@type': 'Question',
    name: faq.q,
    acceptedAnswer: {
      '@type': 'Answer',
      text: faq.a,
    },
  })),
}

const routes = {
  '/': {
    title: `${SITE_NAME} — Fundraise Readiness Score for Indian Startups`,
    description: defaultDescription,
  },
  '/pricing': {
    title: `Pricing — ${SITE_NAME}`,
    description:
      'Start free, then upgrade to Pro at ₹999/month or Advisor at ₹4,999/month for unlimited companies, PDF gap reports, and fix-it guidance.',
    jsonLd: faqJsonLd,
  },
  '/login': {
    title: `Log in — ${SITE_NAME}`,
    description: 'Sign in to your FundraiseReady account to run compliance checks and view your readiness score.',
  },
  '/register': {
    title: `Create your free account — ${SITE_NAME}`,
    description:
      'Create a free FundraiseReady account and get an instant fundraise readiness score for your Indian startup.',
  },
  '/forgot-password': {
    title: `Reset your password — ${SITE_NAME}`,
    description: 'Request a password reset link for your FundraiseReady account.',
    noindex: true,
  },
  '/reset-password': {
    title: `Set a new password — ${SITE_NAME}`,
    description: 'Choose a new password for your FundraiseReady account.',
    noindex: true,
  },
  '/verify-email': {
    title: `Verify your email — ${SITE_NAME}`,
    description: 'Confirm your email address to finish setting up your FundraiseReady account.',
    noindex: true,
  },
}

function appPage(pathname) {
  const pages = {
    '/app': { name: 'Dashboard', path: '/app', description: 'Your companies and compliance findings.' },
    '/app/settings': { name: 'Settings', description: 'Manage your FundraiseReady profile and plan.' },
  }

  if (pages[pathname]) {
    return { ...pages[pathname], breadcrumbs: [pages['/app']] }
  }
  if (pathname.startsWith('/app/upload/')) {
    return {
      name: 'Upload Documents',
      description: 'Upload cap tables and compliance documents.',
      breadcrumbs: [pages['/app'], { name: 'Upload Documents' }],
    }
  }
  if (pathname.startsWith('/app/report/')) {
    return {
      name: 'Gap Report',
      description: 'Your fundraise compliance gap report.',
      breadcrumbs: [pages['/app'], { name: 'Gap Report' }],
    }
  }
  return { name: 'Dashboard', description: 'Your companies and compliance findings.', breadcrumbs: [pages['/app']] }
}

export function getSeoForPath(pathname) {
  if (pathname === '/app' || pathname.startsWith('/app/')) {
    const page = appPage(pathname)
    return {
      title: `${page.name} — ${SITE_NAME}`,
      description: page.description,
      noindex: true,
      breadcrumbs: page.breadcrumbs,
    }
  }

  const route = routes[pathname]
  if (!route) {
    return {
      title: `Page not found — ${SITE_NAME}`,
      description: 'The page you are looking for does not exist.',
      noindex: true,
    }
  }

  return route
}
