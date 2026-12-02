import { useEffect, useState } from 'react'
import { NavLink, Outlet, useLocation } from 'react-router-dom'
import { useAuth } from '../context/AuthContext'
import Icon from './Icon'

type NavItem = { to: string; label: string; icon: string }

const groups: { label: string; items: NavItem[] }[] = [
  {
    label: 'Overview',
    items: [{ to: '/', label: 'Dashboard', icon: 'dashboard' }]
  },
  {
    label: 'Cost Intelligence',
    items: [
      { to: '/analytics', label: 'Cost Analytics', icon: 'analytics' },
      { to: '/accounts', label: 'Cloud Accounts', icon: 'cloud' },
      { to: '/imports', label: 'Billing Imports', icon: 'upload' },
      { to: '/resources', label: 'Resources', icon: 'server' }
    ]
  },
  {
    label: 'Financial Control',
    items: [
      { to: '/budgets', label: 'Budgets', icon: 'wallet' },
      { to: '/anomalies', label: 'Anomalies', icon: 'alert' },
      { to: '/forecasts', label: 'Forecasts', icon: 'trend' },
      { to: '/optimizations', label: 'Optimizations', icon: 'zap' }
    ]
  },
  {
    label: 'FinOps Operations',
    items: [
      { to: '/allocations', label: 'Allocations', icon: 'pie' },
      { to: '/chargeback', label: 'Chargeback', icon: 'card' },
      { to: '/reports', label: 'Reports', icon: 'file' },
      { to: '/schedules', label: 'Scheduled Reports', icon: 'calendar' },
      { to: '/exports', label: 'Export Center', icon: 'download' },
      { to: '/saved-views', label: 'Saved Views', icon: 'bookmark' }
    ]
  },
  {
    label: 'Governance',
    items: [
      { to: '/notifications', label: 'Notifications', icon: 'bell' },
      { to: '/organization', label: 'Organization', icon: 'users' },
      { to: '/audit', label: 'Audit Logs', icon: 'list' },
      { to: '/compliance', label: 'Compliance', icon: 'shield' }
    ]
  }
]

const flatLinks = groups.flatMap((group) => group.items)

export default function Layout() {
  const { auth, logout, setActiveOrganization } = useAuth()
  const location = useLocation()
  const [menuOpen, setMenuOpen] = useState(false)
  const activeLink = flatLinks.find((link) =>
    link.to === '/' ? location.pathname === '/' : location.pathname.startsWith(link.to)
  )
  const initials = (auth?.fullName || auth?.email || 'CC')
    .split(/[.\s@]/)
    .filter(Boolean)
    .slice(0, 2)
    .map((part) => part.charAt(0).toUpperCase())
    .join('')

  useEffect(() => setMenuOpen(false), [location.pathname])

  return (
    <div className={`shell ${menuOpen ? 'menu-open' : ''}`}>
      <aside className="sidebar">
        <div className="brand-block">
          <div className="brand-mark">
            <span />
            <span />
            <span />
          </div>
          <div>
            <div className="brand">CloudCostX</div>
            <div className="brand-sub">FinOps intelligence</div>
          </div>
        </div>

        <nav className="nav-groups">
          {groups.map((group) => (
            <div className="nav-group" key={group.label}>
              <div className="nav-label">{group.label}</div>
              {group.items.map((link) => (
                <NavLink
                  key={link.to}
                  to={link.to}
                  end={link.to === '/'}
                  className={({ isActive }) => `nav ${isActive ? 'active' : ''}`}
                >
                  <span className="nav-icon">
                    <Icon name={link.icon} size={17} />
                  </span>
                  <span>{link.label}</span>
                </NavLink>
              ))}
            </div>
          ))}
        </nav>

        <div className="sidebar-footer">
          <span className="live-dot" />
          <div>
            <strong>All systems operational</strong>
            <span>Live cost telemetry</span>
          </div>
        </div>
      </aside>

      <div className="main">
        <header className="topbar">
          <div className="topbar-title">
            <button className="icon-btn menu-btn" onClick={() => setMenuOpen((open) => !open)} aria-label="Toggle navigation">
              <Icon name={menuOpen ? 'close' : 'menu'} size={20} />
            </button>
            <div>
              <div className="eyebrow">Enterprise FinOps Platform</div>
              <h1>{activeLink?.label || 'Dashboard'}</h1>
            </div>
          </div>
          <div className="topbar-actions">
            <div className="org-switcher">
              <span>Workspace</span>
              <select
                value={auth?.activeOrganizationId || ''}
                onChange={(e) => setActiveOrganization(e.target.value)}
                aria-label="Active organization"
              >
                {auth?.organizations?.map((o) => (
                  <option key={o.organizationId} value={o.organizationId}>
                    {o.organizationName}
                  </option>
                ))}
              </select>
            </div>
            <div className="user-chip">
              <div className="avatar">{initials}</div>
              <div className="user-meta">
                <strong>{auth?.fullName || 'CloudCostX user'}</strong>
                <span>{auth?.email}</span>
              </div>
            </div>
            <button className="icon-btn logout-btn" onClick={logout} aria-label="Logout" title="Logout">
              <Icon name="logout" size={19} />
            </button>
          </div>
        </header>
        <main className="content page-enter" key={location.pathname}>
          <Outlet />
        </main>
      </div>
      {menuOpen && <button className="sidebar-scrim" aria-label="Close navigation" onClick={() => setMenuOpen(false)} />}
    </div>
  )
}
