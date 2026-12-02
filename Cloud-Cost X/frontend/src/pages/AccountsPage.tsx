import { FormEvent, useEffect, useState } from 'react'
import { Cell, Pie, PieChart, ResponsiveContainer, Tooltip } from 'recharts'
import client from '../api/client'
import Icon from '../components/Icon'
import SavedViews from '../components/SavedViews'
import { Empty, ErrorState, Loading } from '../components/State'

type Provider = { code: string; displayName: string; capabilities?: string; active: boolean }
type Filters = { query: string; provider: string; status: string }

const emptyFilters: Filters = { query: '', provider: '', status: '' }
const colors = ['#38e1ff', '#8b5cf6', '#34d399', '#fbbf24', '#fb7185', '#60a5fa']
const chartTooltip = {
  background: 'rgba(8, 15, 30, 0.96)',
  border: '1px solid rgba(120, 160, 220, 0.22)',
  borderRadius: 14,
  boxShadow: '0 20px 45px rgba(0, 0, 0, 0.45)',
  color: '#eaf2ff'
}

export default function AccountsPage() {
  const [items, setItems] = useState<any[]>([])
  const [providers, setProviders] = useState<Provider[]>([])
  const [filters, setFilters] = useState<Filters>(emptyFilters)
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(true)
  const [form, setForm] = useState({
    provider: 'AWS',
    accountIdentifier: '',
    displayName: '',
    accountType: '',
    integrationMode: 'CSV_IMPORT',
    secretReference: ''
  })

  const load = () => {
    setLoading(true)
    Promise.all([client.get('/v1/cloud-accounts'), client.get('/v1/cloud-accounts/providers')])
      .then(([a, p]) => {
        setItems(a.data)
        setProviders(p.data)
      })
      .catch((e: any) => setError(e.response?.data?.message || 'Failed to load accounts'))
      .finally(() => setLoading(false))
  }

  useEffect(load, [])

  const submit = async (e: FormEvent) => {
    e.preventDefault()
    setError('')
    try {
      await client.post('/v1/cloud-accounts', form)
      setForm({ ...form, accountIdentifier: '', displayName: '', accountType: '', secretReference: '' })
      load()
    } catch (e: any) {
      setError(e.response?.data?.message || 'Failed to create account')
    }
  }

  const refresh = async (id: string) => {
    try {
      await client.post(`/v1/cloud-accounts/${id}/health-check`)
      load()
    } catch (e: any) {
      setError(e.response?.data?.message || 'Refresh failed')
    }
  }

  if (loading) return <Loading />

  const providerOptions = providers.filter((p) => p.active).length
    ? providers
        .filter((p) => p.active)
        .map((p) => (
          <option key={p.code} value={p.code}>
            {p.displayName}
          </option>
        ))
    : [
        <option key="AWS" value="AWS">
          AWS
        </option>,
        <option key="AZURE" value="AZURE">
          AZURE
        </option>,
        <option key="GCP" value="GCP">
          GCP
        </option>
      ]

  const shown = items.filter((account) => {
    if (filters.provider && String(account.provider).toUpperCase() !== filters.provider.toUpperCase()) return false
    if (filters.status && String(account.status).toUpperCase() !== filters.status.toUpperCase()) return false
    if (filters.query) {
      const haystack = `${account.displayName || ''} ${account.accountIdentifier || ''}`.toLowerCase()
      if (!haystack.includes(filters.query.toLowerCase())) return false
    }
    return true
  })

  const providerData = Object.entries(
    shown.reduce<Record<string, number>>((acc, account) => {
      const provider = String(account.provider || 'OTHER')
      acc[provider] = (acc[provider] || 0) + 1
      return acc
    }, {})
  ).map(([provider, count]) => ({ provider, count }))
  const connected = shown.filter((account) => String(account.status).toUpperCase() === 'CONNECTED').length

  return (
    <div className="grid">
      <div className="card">
        <h2>Cloud Accounts</h2>
        {error && <ErrorState message={error} />}
        <form className="form cols2" onSubmit={submit}>
          <label>
            Provider
            <select value={form.provider} onChange={(e) => setForm({ ...form, provider: e.target.value })}>
              {providerOptions}
            </select>
          </label>
          <label>
            Account Identifier
            <input
              value={form.accountIdentifier}
              onChange={(e) => setForm({ ...form, accountIdentifier: e.target.value })}
              required
            />
          </label>
          <label>
            Display Name
            <input
              value={form.displayName}
              onChange={(e) => setForm({ ...form, displayName: e.target.value })}
              required
            />
          </label>
          <label>
            Account Type
            <input value={form.accountType} onChange={(e) => setForm({ ...form, accountType: e.target.value })} />
          </label>
          <label>
            Integration Mode
            <input
              value={form.integrationMode}
              onChange={(e) => setForm({ ...form, integrationMode: e.target.value })}
            />
          </label>
          <label>
            Secret Reference
            <input
              value={form.secretReference}
              onChange={(e) => setForm({ ...form, secretReference: e.target.value })}
              placeholder="ENV:/VAULT:/SECRETS_MANAGER:"
            />
          </label>
          <div className="row">
            <button className="btn">Add Account</button>
          </div>
        </form>
      </div>

      <div className="card">
        <div className="form cols2">
          <label>
            Search
            <input
              value={filters.query}
              onChange={(e) => setFilters({ ...filters, query: e.target.value })}
              placeholder="Name or identifier"
            />
          </label>
          <label>
            Provider
            <input
              value={filters.provider}
              onChange={(e) => setFilters({ ...filters, provider: e.target.value })}
              placeholder="AWS"
            />
          </label>
          <label>
            Status
            <input
              value={filters.status}
              onChange={(e) => setFilters({ ...filters, status: e.target.value })}
              placeholder="CONNECTED"
            />
          </label>
        </div>
        <div className="row" style={{ marginTop: 12 }}>
          <button className="btn secondary" onClick={() => setFilters(emptyFilters)}>
            Clear
          </button>
        </div>
        <SavedViews
          resourceType="ACCOUNTS"
          filters={filters}
          onApply={(incoming) =>
            setFilters({
              query: String(incoming.query || ''),
              provider: String(incoming.provider || ''),
              status: String(incoming.status || '')
            })
          }
        />
      </div>

      <div className="grid cards stat-grid">
        <div className="card stat-card tone-cyan">
          <div className="stat-top">
            <span className="stat-icon">
              <Icon name="cloud" size={18} />
            </span>
          </div>
          <div className="muted">Cloud Accounts</div>
          <div className="metric">{shown.length}</div>
          <div className="stat-meta">Matching current filters</div>
        </div>
        <div className="card stat-card tone-emerald">
          <div className="stat-top">
            <span className="stat-icon">
              <Icon name="shield" size={18} />
            </span>
          </div>
          <div className="muted">Connected</div>
          <div className="metric">{connected}</div>
          <div className="stat-meta">Healthy integrations</div>
        </div>
        <div className="card stat-card tone-violet">
          <div className="stat-top">
            <span className="stat-icon">
              <Icon name="server" size={18} />
            </span>
          </div>
          <div className="muted">Providers</div>
          <div className="metric">{providerData.length}</div>
          <div className="stat-meta">Distinct cloud platforms</div>
        </div>
      </div>

      {providerData.length > 0 && (
        <div className="card chart-card">
          <div className="card-heading">
            <div>
              <h3>Provider Coverage</h3>
              <p>Account distribution across connected cloud providers.</p>
            </div>
            <span className="chip">
              <Icon name="cloud" size={14} />
              Coverage
            </span>
          </div>
          <div className="dashboard-charts">
            <div className="donut-wrap">
              <ResponsiveContainer width="100%" height={230}>
                <PieChart>
                  <Pie
                    data={providerData}
                    dataKey="count"
                    nameKey="provider"
                    innerRadius={62}
                    outerRadius={90}
                    paddingAngle={4}
                    stroke="rgba(8,15,30,.8)"
                    strokeWidth={3}
                    animationDuration={1100}
                  >
                    {providerData.map((_: any, i: number) => (
                      <Cell key={i} fill={colors[i % colors.length]} />
                    ))}
                  </Pie>
                  <Tooltip contentStyle={chartTooltip} />
                </PieChart>
              </ResponsiveContainer>
              <div className="donut-center">
                <span>Accounts</span>
                <strong>{shown.length}</strong>
              </div>
            </div>
            <ul className="chart-legend">
              {providerData.map((row, i) => (
                <li key={row.provider}>
                  <span className="legend-dot" style={{ background: colors[i % colors.length] }} />
                  <span>{row.provider}</span>
                  <strong>{row.count}</strong>
                </li>
              ))}
            </ul>
          </div>
        </div>
      )}

      <div className="card">
        {shown.length ? (
          <table>
            <thead>
              <tr>
                <th>Display</th>
                <th>Provider</th>
                <th>Identifier</th>
                <th>Status</th>
                <th>Integration</th>
                <th></th>
              </tr>
            </thead>
            <tbody>
              {shown.map((i: any) => (
                <tr key={i.id}>
                  <td>{i.displayName}</td>
                  <td>{i.provider}</td>
                  <td>{i.accountIdentifier}</td>
                  <td>
                    <span className="pill">{i.status}</span>
                  </td>
                  <td>{i.integrationMode}</td>
                  <td>
                    <button className="btn secondary" onClick={() => refresh(i.id)}>
                      Refresh
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        ) : (
          <Empty label="No cloud accounts match the current filters." />
        )}
      </div>
    </div>
  )
}
