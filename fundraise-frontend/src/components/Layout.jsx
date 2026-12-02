import { Outlet, Link, useNavigate, useLocation } from 'react-router-dom'
import { useAuth } from '../hooks/useAuth'
import { useState } from 'react'

const navItems = [
  { path: '/app', label: 'Dashboard' },
  { path: '/app/settings', label: 'Settings' },
]

export default function Layout() {
  const { user, logout } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false)

  const handleLogout = () => {
    logout()
    navigate('/login')
  }

  const isActive = (path) => {
    if (path === '/app') return location.pathname === '/app'
    return location.pathname.startsWith(path)
  }

  const crumb =
    (location.pathname.includes('upload') && 'Upload documents') ||
    (location.pathname.includes('report') && 'Gap report') ||
    (location.pathname.includes('settings') && 'Settings') ||
    null

  return (
    <div className="c-shell">
      <header className="c-topbar">
        <div className="c-wrap c-topbar-inner">
          <Link to="/" className="c-mark">
            <span className="c-mark-glyph" aria-hidden="true">FR</span>
            <span className="c-mark-name">FundraiseReady</span>
          </Link>

          <nav className="c-nav" aria-label="Main">
            {navItems.map((item) => (
              <Link
                key={item.path}
                to={item.path}
                className="c-nav-link"
                aria-current={isActive(item.path) ? 'page' : undefined}
              >
                {item.label}
              </Link>
            ))}
          </nav>

          <div className="c-right">
            <span className="c-user">{user?.name || user?.email}</span>
            <button type="button" onClick={handleLogout} className="c-logout">
              Log out
            </button>
            <button
              type="button"
              onClick={() => setMobileMenuOpen(!mobileMenuOpen)}
              className="c-menu-toggle"
              aria-expanded={mobileMenuOpen}
              aria-controls="app-mobile-nav"
            >
              {mobileMenuOpen ? 'Close' : 'Menu'}
            </button>
          </div>
        </div>

        {mobileMenuOpen && (
          <nav id="app-mobile-nav" className="c-mobile-nav" aria-label="Main, mobile">
            <div className="c-wrap">
              {navItems.map((item) => (
                <Link
                  key={item.path}
                  to={item.path}
                  onClick={() => setMobileMenuOpen(false)}
                  aria-current={isActive(item.path) ? 'page' : undefined}
                >
                  {item.label}
                </Link>
              ))}
            </div>
          </nav>
        )}
      </header>

      {location.pathname !== '/app' && (
        <div className="c-wrap">
          <div className="c-crumb">
            <Link to="/app">Dashboard</Link>
            <span aria-hidden="true">/</span>
            <span>{crumb}</span>
          </div>
        </div>
      )}

      <main className="c-wrap c-main">
        <Outlet />
      </main>
    </div>
  )
}
