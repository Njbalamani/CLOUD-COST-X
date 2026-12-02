import { useEffect, useState } from 'react'
import {
  Area,
  CartesianGrid,
  ComposedChart,
  Line,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis
} from 'recharts'
import client from '../api/client'
import Icon from '../components/Icon'
import SavedViews from '../components/SavedViews'
import { Empty, ErrorState, Loading } from '../components/State'

type Filters = { query: string; scopeType: string; method: string }

const emptyFilters: Filters = { query: '', scopeType: '', method: '' }
const chartTooltip = {
  background: 'rgba(8, 15, 30, 0.96)',
  border: '1px solid rgba(120, 160, 220, 0.22)',
  borderRadius: 14,
  boxShadow: '0 20px 45px rgba(0, 0, 0, 0.45)',
  color: '#eaf2ff'
}

export default function ForecastsPage() {
  const [items, setItems] = useState<any[]>([])
  const [filters, setFilters] = useState<Filters>(emptyFilters)
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(true)

  const load = () => {
    setLoading(true)
    client
      .get('/v1/forecasts')
      .then((r) => setItems(r.data))
      .catch((e: any) => setError(e.response?.data?.message || 'Failed to load forecasts'))
      .finally(() => setLoading(false))
  }

  useEffect(load, [])

  const generate = async () => {
    try {
      await client.post('/v1/forecasts/generate', { scopeType: 'ORGANIZATION', period: 'MONTHLY', monthsAhead: 1 })
      load()
    } catch (e: any) {
      setError(e.response?.data?.message || 'Generate failed')
    }
  }

  if (loading) return <Loading />

  const shown = items.filter((forecast) => {
    if (filters.scopeType && String(forecast.scopeType).toUpperCase() !== filters.scopeType.toUpperCase()) return false
    if (filters.method && String(forecast.method).toUpperCase() !== filters.method.toUpperCase()) return false
    if (filters.query) {
      const haystack = `${forecast.scopeKey || ''} ${forecast.assumptions || ''}`.toLowerCase()
      if (!haystack.includes(filters.query.toLowerCase())) return false
    }
    return true
  })

  const chartData = shown
    .filter((forecast) => forecast.periodStart)
    .slice()
    .sort((a, b) => String(a.periodStart).localeCompare(String(b.periodStart)))
    .map((forecast) => ({
      period: String(forecast.periodStart).slice(5),
      forecast: Number(forecast.forecastAmount),
      lower: Number(forecast.lowerBound),
      upper: Number(forecast.upperBound)
    }))

  const totalForecast = chartData.reduce((sum, row) => sum + (row.forecast || 0), 0)
  const avgConfidence = chartData.length
    ? Math.round(
        chartData.reduce((sum, row) => {
          if (!row.forecast) return sum
          const spread = (row.upper - row.lower) / row.forecast
          return sum + Math.max(0, 100 - spread * 100)
        }, 0) / chartData.length
      )
    : 0

  return (
    <div className="grid">
      <div className="card row" style={{ justifyContent: 'space-between' }}>
        <h2>Forecasts</h2>
        <button className="btn" onClick={generate}>
          Generate Forecast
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
              placeholder="Scope or assumptions"
            />
          </label>
          <label>
            Scope type
            <input
              value={filters.scopeType}
              onChange={(e) => setFilters({ ...filters, scopeType: e.target.value })}
              placeholder="ORGANIZATION"
            />
          </label>
          <label>
            Method
            <input
              value={filters.method}
              onChange={(e) => setFilters({ ...filters, method: e.target.value })}
              placeholder="LINEAR"
            />
          </label>
        </div>
        <div className="row" style={{ marginTop: 12 }}>
          <button className="btn secondary" onClick={() => setFilters(emptyFilters)}>
            Clear
          </button>
        </div>
        <SavedViews
          resourceType="FORECASTS"
          filters={filters}
          onApply={(incoming) =>
            setFilters({
              query: String(incoming.query || ''),
              scopeType: String(incoming.scopeType || ''),
              method: String(incoming.method || '')
            })
          }
        />
      </div>

      <div className="grid cards stat-grid">
        <div className="card stat-card tone-cyan">
          <div className="stat-top">
            <span className="stat-icon">
              <Icon name="calendar" size={18} />
            </span>
          </div>
          <div className="muted">Forecasted Spend</div>
          <div className="metric">${totalForecast.toLocaleString()}</div>
          <div className="stat-meta">Across visible forecasts</div>
        </div>
        <div className="card stat-card tone-violet">
          <div className="stat-top">
            <span className="stat-icon">
              <Icon name="trend" size={18} />
            </span>
          </div>
          <div className="muted">Forecast Confidence</div>
          <div className="metric">{avgConfidence}%</div>
          <div className="stat-meta">Based on bound spread</div>
        </div>
        <div className="card stat-card tone-emerald">
          <div className="stat-top">
            <span className="stat-icon">
              <Icon name="list" size={18} />
            </span>
          </div>
          <div className="muted">Forecasts</div>
          <div className="metric">{shown.length}</div>
          <div className="stat-meta">Matching current filters</div>
        </div>
      </div>

      <div className="card chart-card">
        <div className="card-heading">
          <div>
            <h3>Forecast Outlook</h3>
            <p>Projected spend with upper and lower confidence bounds.</p>
          </div>
          <span className="chip">
            <Icon name="activity" size={14} />
            Projection
          </span>
        </div>
        {chartData.length ? (
          <ResponsiveContainer width="100%" height={320}>
            <ComposedChart data={chartData}>
              <defs>
                <linearGradient id="forecastGradient" x1="0" y1="0" x2="0" y2="1">
                  <stop offset="0%" stopColor="#8b5cf6" stopOpacity={0.4} />
                  <stop offset="100%" stopColor="#8b5cf6" stopOpacity={0} />
                </linearGradient>
              </defs>
              <CartesianGrid strokeDasharray="4 8" vertical={false} stroke="rgba(120,160,220,.14)" />
              <XAxis dataKey="period" stroke="#8ea2c4" tickLine={false} axisLine={false} />
              <YAxis stroke="#8ea2c4" tickLine={false} axisLine={false} />
              <Tooltip contentStyle={chartTooltip} />
              <Line type="monotone" dataKey="upper" stroke="#34d399" strokeDasharray="5 6" dot={false} />
              <Line type="monotone" dataKey="lower" stroke="#fb7185" strokeDasharray="5 6" dot={false} />
              <Area
                type="monotone"
                dataKey="forecast"
                stroke="#a78bfa"
                strokeWidth={2.5}
                fill="url(#forecastGradient)"
                animationDuration={1200}
              />
            </ComposedChart>
          </ResponsiveContainer>
        ) : (
          <Empty label="No forecast periods to chart." />
        )}
      </div>

      <div className="card">
        {shown.length ? (
          <table>
            <thead>
              <tr>
                <th>Period</th>
                <th>Scope</th>
                <th>Forecast</th>
                <th>Lower</th>
                <th>Upper</th>
                <th>Method</th>
                <th>Assumptions</th>
              </tr>
            </thead>
            <tbody>
              {shown.map((f: any) => (
                <tr key={f.id}>
                  <td>
                    {f.periodStart} → {f.periodEnd}
                  </td>
                  <td>
                    {f.scopeType}
                    {f.scopeKey ? `:${f.scopeKey}` : ''}
                  </td>
                  <td>${f.forecastAmount}</td>
                  <td>${f.lowerBound}</td>
                  <td>${f.upperBound}</td>
                  <td>{f.method}</td>
                  <td>{f.assumptions}</td>
                </tr>
              ))}
            </tbody>
          </table>
        ) : (
          <Empty label="No forecasts match the current filters." />
        )}
      </div>
    </div>
  )
}
