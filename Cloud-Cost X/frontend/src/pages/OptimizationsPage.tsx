import { useEffect, useState } from 'react'
import { Bar, BarChart, CartesianGrid, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts'
import client from '../api/client'
import Icon from '../components/Icon'
import SavedViews from '../components/SavedViews'
import { Empty, ErrorState, Loading } from '../components/State'

type Filters = { query: string; type: string; status: string }

const emptyFilters: Filters = { query: '', type: '', status: '' }
const chartTooltip = {
  background: 'rgba(8, 15, 30, 0.96)',
  border: '1px solid rgba(120, 160, 220, 0.22)',
  borderRadius: 14,
  boxShadow: '0 20px 45px rgba(0, 0, 0, 0.45)',
  color: '#eaf2ff'
}

export default function OptimizationsPage() {
  const [items, setItems] = useState<any[]>([])
  const [filters, setFilters] = useState<Filters>(emptyFilters)
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(true)

  const load = () => {
    setLoading(true)
    client
      .get('/v1/optimizations')
      .then((r) => setItems(r.data.content || r.data || []))
      .catch((e: any) => setError(e.response?.data?.message || 'Failed to load recommendations'))
      .finally(() => setLoading(false))
  }

  useEffect(load, [])

  const generate = async () => {
    try {
      await client.post('/v1/optimizations/generate', {})
      load()
    } catch (e: any) {
      setError(e.response?.data?.message || 'Generate failed')
    }
  }

  const decide = async (id: string, decision: string) => {
    try {
      await client.post(`/v1/optimizations/${id}/decision`, { decision })
      load()
    } catch (e: any) {
      setError(e.response?.data?.message || 'Decision failed')
    }
  }

  if (loading) return <Loading />

  const shown = items.filter((recommendation) => {
    if (filters.type && String(recommendation.type).toUpperCase() !== filters.type.toUpperCase()) return false
    if (filters.status && String(recommendation.status).toUpperCase() !== filters.status.toUpperCase()) return false
    if (filters.query) {
      const haystack = `${recommendation.reason || ''} ${recommendation.recommendedAction || ''}`.toLowerCase()
      if (!haystack.includes(filters.query.toLowerCase())) return false
    }
    return true
  })

  const totalSavings = shown.reduce((sum, recommendation) => sum + (Number(recommendation.estimatedSavings) || 0), 0)
  const pending = shown.filter((recommendation) => String(recommendation.status).toUpperCase() === 'PENDING').length
  const typeData = Object.entries(
    shown.reduce<Record<string, number>>((acc, recommendation) => {
      const type = String(recommendation.type || 'OTHER')
      acc[type] = (acc[type] || 0) + (Number(recommendation.estimatedSavings) || 0)
      return acc
    }, {})
  )
    .map(([type, savings]) => ({ type, savings }))
    .sort((a, b) => b.savings - a.savings)
    .slice(0, 6)

  return (
    <div className="grid">
      <div className="card row" style={{ justifyContent: 'space-between' }}>
        <h2>Optimization Recommendations</h2>
        <button className="btn" onClick={generate}>
          Generate
        </button>
      </div>
      {error && <ErrorState message={error} />}

      <div className="card">
        <div className="form cols2">
          <label>
            Search
            <input
              value={filters.query}
              onChange={(e) => setFilters({ ...filters, query: e.target.value })}
              placeholder="Reason or action"
            />
          </label>
          <label>
            Type
            <input
              value={filters.type}
              onChange={(e) => setFilters({ ...filters, type: e.target.value })}
              placeholder="RIGHTSIZE"
            />
          </label>
          <label>
            Status
            <input
              value={filters.status}
              onChange={(e) => setFilters({ ...filters, status: e.target.value })}
              placeholder="PENDING"
            />
          </label>
        </div>
        <div className="row" style={{ marginTop: 12 }}>
          <button className="btn secondary" onClick={() => setFilters(emptyFilters)}>
            Clear
          </button>
        </div>
        <SavedViews
          resourceType="OPTIMIZATIONS"
          filters={filters}
          onApply={(incoming) =>
            setFilters({
              query: String(incoming.query || ''),
              type: String(incoming.type || ''),
              status: String(incoming.status || '')
            })
          }
        />
      </div>

      <div className="grid cards stat-grid">
        <div className="card stat-card tone-emerald">
          <div className="stat-top">
            <span className="stat-icon">
              <Icon name="zap" size={18} />
            </span>
          </div>
          <div className="muted">Potential Savings</div>
          <div className="metric">${totalSavings.toLocaleString()}</div>
          <div className="stat-meta">Across matching recommendations</div>
        </div>
        <div className="card stat-card tone-amber">
          <div className="stat-top">
            <span className="stat-icon">
              <Icon name="list" size={18} />
            </span>
          </div>
          <div className="muted">Pending Review</div>
          <div className="metric">{pending}</div>
          <div className="stat-meta">Awaiting a decision</div>
        </div>
        <div className="card stat-card tone-cyan">
          <div className="stat-top">
            <span className="stat-icon">
              <Icon name="spark" size={18} />
            </span>
          </div>
          <div className="muted">Recommendations</div>
          <div className="metric">{shown.length}</div>
          <div className="stat-meta">Matching current filters</div>
        </div>
      </div>

      {typeData.length > 0 && (
        <div className="card chart-card">
          <div className="card-heading">
            <div>
              <h3>Savings by Recommendation Type</h3>
              <p>Estimated savings opportunity grouped by optimization type.</p>
            </div>
            <span className="chip">
              <Icon name="trend" size={14} />
              Opportunity
            </span>
          </div>
          <ResponsiveContainer width="100%" height={280}>
            <BarChart data={typeData} barCategoryGap={30}>
              <defs>
                <linearGradient id="savingsGradient" x1="0" y1="0" x2="0" y2="1">
                  <stop offset="0%" stopColor="#34d399" stopOpacity={0.95} />
                  <stop offset="100%" stopColor="#38e1ff" stopOpacity={0.4} />
                </linearGradient>
              </defs>
              <CartesianGrid strokeDasharray="4 8" vertical={false} stroke="rgba(120,160,220,.14)" />
              <XAxis dataKey="type" stroke="#8ea2c4" tickLine={false} axisLine={false} />
              <YAxis stroke="#8ea2c4" tickLine={false} axisLine={false} />
              <Tooltip cursor={{ fill: 'rgba(56,225,255,.06)' }} contentStyle={chartTooltip} />
              <Bar dataKey="savings" fill="url(#savingsGradient)" radius={[10, 10, 4, 4]} animationDuration={1100} />
            </BarChart>
          </ResponsiveContainer>
        </div>
      )}

      <div className="card">
        {shown.length ? (
          <table>
            <thead>
              <tr>
                <th>Type</th>
                <th>Reason</th>
                <th>Est. Savings</th>
                <th>Action</th>
                <th>Status</th>
                <th></th>
              </tr>
            </thead>
            <tbody>
              {shown.map((r: any) => (
                <tr key={r.id}>
                  <td>{r.type}</td>
                  <td>{r.reason}</td>
                  <td>
                    ${r.estimatedSavings} {r.currency}
                  </td>
                  <td>{r.recommendedAction}</td>
                  <td>
                    <span className="pill">{r.status}</span>
                  </td>
                  <td className="row">
                    <button className="btn secondary" onClick={() => decide(r.id, 'APPROVE')}>
                      Approve
                    </button>
                    <button className="btn secondary" onClick={() => decide(r.id, 'REJECT')}>
                      Reject
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        ) : (
          <Empty label="No recommendations match the current filters." />
        )}
      </div>
    </div>
  )
}
