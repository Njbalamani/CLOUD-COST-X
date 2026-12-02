import { useEffect, useState } from 'react'
import { Bar, BarChart, CartesianGrid, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts'
import client from '../api/client'
import Icon from '../components/Icon'
import SavedViews from '../components/SavedViews'
import { Empty, ErrorState, Loading } from '../components/State'

type Filters = { query: string; severity: string; scopeType: string }

const emptyFilters: Filters = { query: '', severity: '', scopeType: '' }
const chartTooltip = {
  background: 'rgba(8, 15, 30, 0.96)',
  border: '1px solid rgba(120, 160, 220, 0.22)',
  borderRadius: 14,
  boxShadow: '0 20px 45px rgba(0, 0, 0, 0.45)',
  color: '#eaf2ff'
}

export default function AnomaliesPage() {
  const [items, setItems] = useState<any[]>([])
  const [filters, setFilters] = useState<Filters>(emptyFilters)
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(true)

  const load = () => {
    setLoading(true)
    client
      .get('/v1/anomalies')
      .then((r) => setItems(r.data.content || r.data || []))
      .catch((e: any) => setError(e.response?.data?.message || 'Failed to load anomalies'))
      .finally(() => setLoading(false))
  }

  useEffect(load, [])

  const detect = async () => {
    setError('')
    try {
      await client.post('/v1/anomalies/detect', {})
      load()
    } catch (e: any) {
      setError(e.response?.data?.message || 'Detection failed')
    }
  }

  if (loading) return <Loading />

  const shown = items.filter((anomaly) => {
    if (filters.severity && String(anomaly.severity).toUpperCase() !== filters.severity.toUpperCase()) return false
    if (filters.scopeType && String(anomaly.scopeType).toUpperCase() !== filters.scopeType.toUpperCase()) return false
    if (filters.query) {
      const haystack = `${anomaly.explanation || ''} ${anomaly.scopeKey || ''}`.toLowerCase()
      if (!haystack.includes(filters.query.toLowerCase())) return false
    }
    return true
  })

  const severityData = ['CRITICAL', 'HIGH', 'MEDIUM', 'LOW']
    .map((severity) => ({
      severity,
      count: shown.filter((anomaly) => String(anomaly.severity).toUpperCase() === severity).length
    }))
    .filter((row) => row.count > 0)

  const highRisk = shown.filter((anomaly) =>
    ['CRITICAL', 'HIGH'].includes(String(anomaly.severity).toUpperCase())
  ).length
  const avgDeviation = shown.length
    ? (
        shown.reduce((sum, anomaly) => sum + Math.abs(Number(anomaly.deviationPct) || 0), 0) / shown.length
      ).toFixed(1)
    : '0.0'

  return (
    <div className="grid">
      <div className="card row" style={{ justifyContent: 'space-between' }}>
        <h2>Anomalies</h2>
        <button className="btn" onClick={detect}>
          Run Detection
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
              placeholder="Explanation or scope"
            />
          </label>
          <label>
            Severity
            <input
              value={filters.severity}
              onChange={(e) => setFilters({ ...filters, severity: e.target.value })}
              placeholder="HIGH"
            />
          </label>
          <label>
            Scope type
            <input
              value={filters.scopeType}
              onChange={(e) => setFilters({ ...filters, scopeType: e.target.value })}
              placeholder="SERVICE"
            />
          </label>
        </div>
        <div className="row" style={{ marginTop: 12 }}>
          <button className="btn secondary" onClick={() => setFilters(emptyFilters)}>
            Clear
          </button>
        </div>
        <SavedViews
          resourceType="ANOMALIES"
          filters={filters}
          onApply={(incoming) =>
            setFilters({
              query: String(incoming.query || ''),
              severity: String(incoming.severity || ''),
              scopeType: String(incoming.scopeType || '')
            })
          }
        />
      </div>

      <div className="grid cards stat-grid">
        <div className="card stat-card tone-cyan">
          <div className="stat-top">
            <span className="stat-icon">
              <Icon name="alert" size={18} />
            </span>
          </div>
          <div className="muted">Detected Anomalies</div>
          <div className="metric">{shown.length}</div>
          <div className="stat-meta">Matching current filters</div>
        </div>
        <div className="card stat-card tone-rose">
          <div className="stat-top">
            <span className="stat-icon">
              <Icon name="shield" size={18} />
            </span>
          </div>
          <div className="muted">High Risk</div>
          <div className="metric">{highRisk}</div>
          <div className="stat-meta">Critical and high severity</div>
        </div>
        <div className="card stat-card tone-amber">
          <div className="stat-top">
            <span className="stat-icon">
              <Icon name="activity" size={18} />
            </span>
          </div>
          <div className="muted">Avg Deviation</div>
          <div className="metric">{avgDeviation}%</div>
          <div className="stat-meta">Mean absolute variance</div>
        </div>
      </div>

      <div className="card chart-card">
        <div className="card-heading">
          <div>
            <h3>Severity Mix</h3>
            <p>How detected anomalies break down by severity.</p>
          </div>
          <span className="chip">
            <Icon name="pie" size={14} />
            Distribution
          </span>
        </div>
        {severityData.length ? (
          <ResponsiveContainer width="100%" height={260}>
            <BarChart data={severityData} barCategoryGap={36}>
              <defs>
                <linearGradient id="severityGradient" x1="0" y1="0" x2="0" y2="1">
                  <stop offset="0%" stopColor="#fb7185" stopOpacity={0.95} />
                  <stop offset="100%" stopColor="#8b5cf6" stopOpacity={0.5} />
                </linearGradient>
              </defs>
              <CartesianGrid strokeDasharray="4 8" vertical={false} stroke="rgba(120,160,220,.14)" />
              <XAxis dataKey="severity" stroke="#8ea2c4" tickLine={false} axisLine={false} />
              <YAxis stroke="#8ea2c4" tickLine={false} axisLine={false} allowDecimals={false} />
              <Tooltip cursor={{ fill: 'rgba(56,225,255,.06)' }} contentStyle={chartTooltip} />
              <Bar dataKey="count" fill="url(#severityGradient)" radius={[10, 10, 4, 4]} animationDuration={1100} />
            </BarChart>
          </ResponsiveContainer>
        ) : (
          <Empty label="No anomalies to chart." />
        )}
      </div>

      <div className="card">
        {shown.length ? (
          <table>
            <thead>
              <tr>
                <th>Date</th>
                <th>Scope</th>
                <th>Expected</th>
                <th>Actual</th>
                <th>Deviation</th>
                <th>Severity</th>
                <th>Explanation</th>
              </tr>
            </thead>
            <tbody>
              {shown.map((a: any) => (
                <tr key={a.id}>
                  <td>{a.detectionDate}</td>
                  <td>
                    {a.scopeType}:{a.scopeKey}
                  </td>
                  <td>${a.expectedAmount}</td>
                  <td>${a.actualAmount}</td>
                  <td>{a.deviationPct}%</td>
                  <td>
                    <span className="pill">{a.severity}</span>
                  </td>
                  <td>{a.explanation}</td>
                </tr>
              ))}
            </tbody>
          </table>
        ) : (
          <Empty label="No anomalies match the current filters." />
        )}
      </div>
    </div>
  )
}
