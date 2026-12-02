import { FormEvent, useState } from 'react'
import { Navigate } from 'react-router-dom'
import { useAuth } from '../context/AuthContext'
import { ErrorState } from '../components/State'
import Icon from '../components/Icon'

export default function LoginPage() {
  const { auth, login, register, loading } = useAuth()
  const [mode, setMode] = useState<'login' | 'register'>('login')
  const [showPassword, setShowPassword] = useState(false)
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [reg, setReg] = useState({
    organizationName: '',
    slug: '',
    adminEmail: '',
    adminPassword: '',
    adminFullName: '',
    defaultCurrency: 'USD',
    description: ''
  })
  const [error, setError] = useState('')

  if (auth?.accessToken) return <Navigate to="/" replace />

  const onLogin = async (e: FormEvent) => {
    e.preventDefault()
    setError('')
    try {
      await login(email, password)
    } catch (err: any) {
      setError(err.response?.data?.message || 'Login failed')
    }
  }

  const onRegister = async (e: FormEvent) => {
    e.preventDefault()
    setError('')
    try {
      await register(reg)
    } catch (err: any) {
      setError(err.response?.data?.message || 'Registration failed')
    }
  }

  return (
    <div className="auth-shell">
      <section className="auth-visual">
        <div className="auth-brand">
          <div className="brand-mark">
            <span />
            <span />
            <span />
          </div>
          <span>CloudCostX</span>
        </div>
        <div className="auth-copy">
          <div className="eyebrow">FinOps command center</div>
          <h1>See every dollar. Move with confidence.</h1>
          <p>
            Unify cloud spend, forecasts, anomaly detection, and chargeback into one intelligent workspace built for
            modern finance and platform teams.
          </p>
        </div>
        <div className="auth-stats">
          <div>
            <Icon name="coin" size={18} />
            <strong>360°</strong>
            <span>cost visibility</span>
          </div>
          <div>
            <Icon name="trend" size={18} />
            <strong>98%</strong>
            <span>forecast accuracy</span>
          </div>
          <div>
            <Icon name="shield" size={18} />
            <strong>SOC 2</strong>
            <span>ready controls</span>
          </div>
        </div>
        <div className="auth-visual-glow" />
      </section>

      <section className="auth-panel">
        <div className="auth-card">
          <div className="auth-heading">
            <div className="eyebrow">Welcome to CloudCostX</div>
            <h2>{mode === 'login' ? 'Sign in to your workspace' : 'Create your organization'}</h2>
            <p>{mode === 'login' ? 'Use your corporate credentials to continue.' : 'Set up a tenant and invite your team in minutes.'}</p>
          </div>

          <div className="auth-tabs">
            <button className={mode === 'login' ? 'active' : ''} onClick={() => { setMode('login'); setError('') }}>
              Sign in
            </button>
            <button className={mode === 'register' ? 'active' : ''} onClick={() => { setMode('register'); setError('') }}>
              Register
            </button>
          </div>

          {error && <ErrorState message={error} />}

          {mode === 'login' ? (
            <form className="auth-form" onSubmit={onLogin}>
              <label>
                Work email
                <div className="input-icon">
                  <Icon name="mail" size={17} />
                  <input
                    type="email"
                    value={email}
                    onChange={(e) => setEmail(e.target.value)}
                    placeholder="you@company.com"
                    required
                  />
                </div>
              </label>
              <label>
                Password
                <div className="input-icon">
                  <Icon name="lock" size={17} />
                  <input
                    type={showPassword ? 'text' : 'password'}
                    value={password}
                    onChange={(e) => setPassword(e.target.value)}
                    placeholder="••••••••"
                    required
                  />
                  <button
                    type="button"
                    className="input-action"
                    onClick={() => setShowPassword((visible) => !visible)}
                    aria-label={showPassword ? 'Hide password' : 'Show password'}
                  >
                    <Icon name={showPassword ? 'eyeOff' : 'eye'} size={17} />
                  </button>
                </div>
              </label>
              <button className="btn btn-glow" disabled={loading}>
                {loading ? <span className="btn-spinner" /> : null}
                {loading ? 'Signing in...' : 'Enter workspace'}
                {!loading && <Icon name="trend" size={17} />}
              </button>
            </form>
          ) : (
            <form className="auth-form" onSubmit={onRegister}>
              <div className="form cols2">
                <label>
                  Organization
                  <input
                    value={reg.organizationName}
                    onChange={(e) => setReg({ ...reg, organizationName: e.target.value })}
                    placeholder="Acme Cloud"
                    required
                  />
                </label>
                <label>
                  Workspace slug
                  <input value={reg.slug} onChange={(e) => setReg({ ...reg, slug: e.target.value })} placeholder="acme-cloud" required />
                </label>
                <label>
                  Admin name
                  <input
                    value={reg.adminFullName}
                    onChange={(e) => setReg({ ...reg, adminFullName: e.target.value })}
                    placeholder="Avery Morgan"
                    required
                  />
                </label>
                <label>
                  Admin email
                  <input
                    type="email"
                    value={reg.adminEmail}
                    onChange={(e) => setReg({ ...reg, adminEmail: e.target.value })}
                    placeholder="avery@acme.com"
                    required
                  />
                </label>
                <label>
                  Admin password
                  <input
                    type="password"
                    value={reg.adminPassword}
                    onChange={(e) => setReg({ ...reg, adminPassword: e.target.value })}
                    required
                  />
                </label>
                <label>
                  Currency
                  <input
                    value={reg.defaultCurrency}
                    onChange={(e) => setReg({ ...reg, defaultCurrency: e.target.value })}
                  />
                </label>
              </div>
              <label>
                Description
                <textarea
                  rows={3}
                  value={reg.description}
                  onChange={(e) => setReg({ ...reg, description: e.target.value })}
                  placeholder="Tell us what your team manages"
                />
              </label>
              <button className="btn btn-glow" disabled={loading}>
                {loading ? <span className="btn-spinner" /> : null}
                {loading ? 'Creating workspace...' : 'Launch organization'}
                {!loading && <Icon name="spark" size={17} />}
              </button>
            </form>
          )}

          <div className="auth-footnote">
            <Icon name="shield" size={15} />
            <span>Encrypted in transit. Tenant-isolated by design.</span>
          </div>
        </div>
      </section>
    </div>
  )
}
