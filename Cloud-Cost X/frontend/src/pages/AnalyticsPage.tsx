import { useEffect, useState } from 'react'
import { Area, AreaChart, CartesianGrid, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts'
import client from '../api/client'
import Icon from '../components/Icon'
import SavedViews from '../components/SavedViews'
import { Empty, ErrorState, Loading } from '../components/State'

type Filters = { from: string; to: string; provider: string; region: string; serviceName: string }

const emptyFilters: Filters = { from: '', to: '', provider: '', region: '', serviceName: '' }
const chartTooltip = {
  background: 'rgba(8, 15, 30, 0.96)',
  border: '1px solid rgba(120, 160, 220, 0.22)',
  borderRadius: 14,
  boxShadow: '0 20px 45px rgba(0, 0, 0, 0.45)',
  color: '#eaf2ff'
}

export default function AnalyticsPage() {
  const [filters, setFilters] = useState<Filters>(emptyFilters)
  const [summary, setSummary] = useState<any>(null)
  const [daily, setDaily] = useState<any[]>([])
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(false)

  const load = async (active: Filters = filters) => {
    setLoading(true)
    setError('')
    try {
      const params: any = { ...active }
      Object.keys(params).forEach((key) => !params[key] && delete params[key])
      const [summaryResponse, dailyResponse] = await Promise.all([
        client.get('/v1/analytics/summary', { params }),
        client.get('/v1/analytics/daily', { params })
      ])
      setSummary(summaryResponse.data)
      setDaily(dailyResponse.data)
    } catch (e: any) {
      setError(e.response?.data?.message || 'Failed to load analytics')
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    load(emptyFilters)
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [])

  return (
    <div className="grid">
      <div className="card">
        <h2>Cost Analytics</h2>
        <div className="form cols2">
          <label>
            From
            <input type="date" value={filters.from} onChange={(e) => setFilters({ ...filters, from: e.target.value })} />
          </label>
          <label>
            To
            <input type="date" value={filters.to} onChange={(e) => setFilters({ ...filters, to: e.target.value })} />
          </label>
          <label>
            Provider
            <input
              value={filters.provider}
              onChange={(e) => setFilters({ ...filters, provider: e.target.value })}
            />
          </label>
          <label>
            Region
            <input value={filters.region} onChange={(e) => setFilters({ ...filters, region: e.target.value })} />
          </label>
          <label>
            Service
            <input
              value={filters.serviceName}
              onChange={(e) => setFilters({ ...filters, serviceName: e.target.value })}
            />
          </label>
        </div>
        <div className="row" style={{ marginTop: 12 }}>
          <button className="btn" onClick={() => load()} disabled={loading}>
            Apply
          </button>
          <button
            className="btn secondary"
            onClick={() => {
              setFilters(emptyFilters)
              load(emptyFilters)
            }}
          >
            Clear
          </button>
        </div>
        <SavedViews
          resourceType="ANALYTICS"
          filters={filters}
          onApply={(incoming) => {
            const next = {
              from: String(incoming.from || ''),
              to: String(incoming.to || ''),
              provider: String(incoming.provider || ''),
              region: String(incoming.region || ''),
              serviceName: String(incoming.serviceName || '')
            }
            setFilters(next)
            load(next)
          }}
        />
      </div>

      {error && <ErrorState message={error} />}
      {loading && <Loading />}
      {summary && (
        <div className="grid cards stat-grid">
          <div className="card stat-card tone-cyan">
            <div className="stat-top">
              <span className="stat-icon">
                <Icon name="coin" size={18} />
              </span>
            </div>
            <div className="muted">Total Cost</div>
            <div className="metric">${summary.totalCost}</div>
            <div className="stat-meta">Filtered spend</div>
          </div>
          <div className="card stat-card tone-violet">
            <div className="stat-top">
              <span className="stat-icon">
                <Icon name="activity" size={18} />
              </span>
            </div>
            <div className="muted">Daily Average</div>
            <div className="metric">${summary.dailyAverage}</div>
            <div className="stat-meta">Average daily burn</div>
          </div>
          <div className="card stat-card tone-emerald">
            <div className="stat-top">
              <span className="stat-icon">
                <Icon name="list" size={18} />
              </span>
            </div>
            <div className="muted">Records</div>
            <div className="metric">{summary.recordCount}</div>
            <div className="stat-meta">Matched billing rows</div>
          </div>
        </div>
      )}
      <div className="card chart-card">
        <div className="card-heading">
          <div>
            <h3>Daily Cost Trend</h3>
            <p>Daily spend for the selected filters.</p>
          </div>
          <span className="chip">
            <Icon name="analytics" size={14} />
            Trend
          </span>
        </div>
        {daily.length ? (
          <ResponsiveContainer width="100%" height={340}>
            <AreaChart data={daily}>
              <defs>
                <linearGradient id="dailyCostGradient" x1="0" y1="0" x2="0" y2="1">
                  <stop offset="0%" stopColor="#38e1ff" stopOpacity={0.42} />
                  <stop offset="55%" stopColor="#8b5cf6" stopOpacity={0.14} />
                  <stop offset="100%" stopColor="#8b5cf6" stopOpacity={0} />
                </linearGradient>
              </defs>
              <CartesianGrid strokeDasharray="4 8" vertical={false} stroke="rgba(120,160,220,.14)" />
              <XAxis dataKey="date" stroke="#8ea2c4" tickLine={false} axisLine={false} />
              <YAxis stroke="#8ea2c4" tickLine={false} axisLine={false} />
              <Tooltip contentStyle={chartTooltip} />
              <Area
                type="monotone"
                dataKey="amount"
                stroke="#38e1ff"
                strokeWidth={2.5}
                fill="url(#dailyCostGradient)"
                animationDuration={1200}
              />
            </AreaChart>
          </ResponsiveContainer>
        ) : (
          <Empty label="Apply filters to view daily cost." />
        )}
      </div>
    </div>
  )
}
