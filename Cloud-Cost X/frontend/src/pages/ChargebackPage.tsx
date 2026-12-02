import { FormEvent, useEffect, useState } from 'react'
import { Bar, BarChart, CartesianGrid, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts'
import client from '../api/client'
import Icon from '../components/Icon'
import { Empty, ErrorState, Loading } from '../components/State'

const chartTooltip = {
  background: 'rgba(8, 15, 30, 0.96)',
  border: '1px solid rgba(120, 160, 220, 0.22)',
  borderRadius: 14,
  boxShadow: '0 20px 45px rgba(0, 0, 0, 0.45)',
  color: '#eaf2ff'
}

export default function ChargebackPage() {
  const [statements, setStatements] = useState<any[]>([])
  const [summary, setSummary] = useState<any>(null)
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(true)
  const [dimension, setDimension] = useState('DEPARTMENT')
  const [range, setRange] = useState({ from: '', to: '' })
  const [form, setForm] = useState({ title: '', dimension: 'DEPARTMENT', from: '', to: '', notes: '' })

  const load = () => {
    setLoading(true)
    const params: any = { dimension }
    if (range.from) params.from = range.from
    if (range.to) params.to = range.to
    Promise.all([client.get('/v1/chargeback/statements'), client.get('/v1/chargeback/summary', { params })])
      .then(([s, sum]) => {
        setStatements(s.data)
        setSummary(sum.data)
        setError('')
      })
      .catch((e: any) => setError(e.response?.data?.message || 'Failed to load chargeback data'))
      .finally(() => setLoading(false))
  }

  useEffect(load, [])

  const generate = async (e: FormEvent) => {
    e.preventDefault()
    setError('')
    try {
      const payload: any = { title: form.title, dimension: form.dimension, notes: form.notes }
      if (form.from) payload.from = form.from
      if (form.to) payload.to = form.to
      await client.post('/v1/chargeback/statements', payload)
      setForm({ ...form, title: '', notes: '' })
      load()
    } catch (e: any) {
      setError(e.response?.data?.message || 'Failed to generate statement')
    }
  }

  const issue = async (id: string) => {
    try {
      await client.post(`/v1/chargeback/statements/${id}/issue`)
      load()
    } catch (e: any) {
      setError(e.response?.data?.message || 'Failed to issue statement')
    }
  }

  const download = async (id: string) => {
    try {
      const res = await client.get(`/v1/chargeback/statements/${id}/download`, { responseType: 'blob' })
      const url = URL.createObjectURL(res.data)
      const anchor = document.createElement('a')
      anchor.href = url
      anchor.download = `chargeback-${id}.csv`
      anchor.click()
      URL.revokeObjectURL(url)
    } catch (e: any) {
      setError(e.response?.data?.message || 'Download failed')
    }
  }

  if (loading) return <Loading />

  const summaryChart = (summary?.items || []).slice(0, 6).map((item: any) => ({
    label: String(item.label || item.key || 'Unknown'),
    amount: Number(item.amount) || 0
  }))

  return (
    <div className="grid">
      <div className="card">
        <h2>Chargeback & Showback</h2>
        {error && <ErrorState message={error} />}
        <div className="form cols2">
          <label>
            Dimension
            <select value={dimension} onChange={(e) => setDimension(e.target.value)}>
              <option value="DEPARTMENT">Department</option>
              <option value="PROJECT">Project</option>
              <option value="COST_CENTER">Cost Center</option>
            </select>
          </label>
          <label>
            From
            <input type="date" value={range.from} onChange={(e) => setRange({ ...range, from: e.target.value })} />
          </label>
          <label>
            To
            <input type="date" value={range.to} onChange={(e) => setRange({ ...range, to: e.target.value })} />
          </label>
        </div>
        <div className="row" style={{ marginTop: 12 }}>
          <button className="btn secondary" onClick={load}>
            Refresh Summary
          </button>
        </div>
        {summary && (
          <>
            <div className="grid cards stat-grid" style={{ marginTop: 14 }}>
              <div className="card stat-card tone-cyan">
                <div className="stat-top">
                  <span className="stat-icon">
                    <Icon name="wallet" size={18} />
                  </span>
                </div>
                <div className="muted">Total Allocated Cost</div>
                <div className="metric">${summary.totalAmount}</div>
                <div className="stat-meta">{summary.dimension} breakdown</div>
              </div>
              <div className="card stat-card tone-amber">
                <div className="stat-top">
                  <span className="stat-icon">
                    <Icon name="alert" size={18} />
                  </span>
                </div>
                <div className="muted">Unassigned</div>
                <div className="metric">${summary.unallocatedAmount}</div>
                <div className="stat-meta">Awaiting allocation rules</div>
              </div>
              <div className="card stat-card tone-emerald">
                <div className="stat-top">
                  <span className="stat-icon">
                    <Icon name="users" size={18} />
                  </span>
                </div>
                <div className="muted">Allocation Groups</div>
                <div className="metric">{summary.items?.length || 0}</div>
                <div className="stat-meta">Distinct cost owners</div>
              </div>
            </div>
            {summaryChart.length > 0 && (
              <div className="card chart-card" style={{ marginTop: 12 }}>
                <div className="card-heading">
                  <div>
                    <h3>Allocation Share</h3>
                    <p>Top groups by allocated amount for the selected period.</p>
                  </div>
                  <span className="chip">
                    <Icon name="pie" size={14} />
                    Breakdown
                  </span>
                </div>
                <ResponsiveContainer width="100%" height={280}>
                  <BarChart data={summaryChart} barCategoryGap={30}>
                    <defs>
                      <linearGradient id="chargebackGradient" x1="0" y1="0" x2="0" y2="1">
                        <stop offset="0%" stopColor="#38e1ff" stopOpacity={0.95} />
                        <stop offset="100%" stopColor="#8b5cf6" stopOpacity={0.45} />
                      </linearGradient>
                    </defs>
                    <CartesianGrid strokeDasharray="4 8" vertical={false} stroke="rgba(120,160,220,.14)" />
                    <XAxis dataKey="label" stroke="#8ea2c4" tickLine={false} axisLine={false} interval={0} />
                    <YAxis stroke="#8ea2c4" tickLine={false} axisLine={false} />
                    <Tooltip cursor={{ fill: 'rgba(56,225,255,.06)' }} contentStyle={chartTooltip} />
                    <Bar dataKey="amount" fill="url(#chargebackGradient)" radius={[10, 10, 4, 4]} animationDuration={1100} />
                  </BarChart>
                </ResponsiveContainer>
              </div>
            )}
            {summary.items?.length ? (
              <div className="table-wrap" style={{ marginTop: 12 }}>
                <table>
                  <thead>
                    <tr>
                      <th>{summary.dimension}</th>
                      <th>Amount</th>
                      <th>Share</th>
                      <th>Records</th>
                    </tr>
                  </thead>
                  <tbody>
                    {summary.items.map((item: any) => (
                      <tr key={item.key}>
                        <td>{item.label}</td>
                        <td>${item.amount}</td>
                        <td>{item.percentage}%</td>
                        <td>{item.recordCount}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            ) : (
              <Empty label="No cost data for this period." />
            )}
          </>
        )}
      </div>

      <div className="card">
        <h3>Generate Statement</h3>
        <form className="form cols2" onSubmit={generate}>
          <label>
            Title
            <input value={form.title} onChange={(e) => setForm({ ...form, title: e.target.value })} required />
          </label>
          <label>
            Dimension
            <select value={form.dimension} onChange={(e) => setForm({ ...form, dimension: e.target.value })}>
              <option value="DEPARTMENT">Department</option>
              <option value="PROJECT">Project</option>
              <option value="COST_CENTER">Cost Center</option>
            </select>
          </label>
          <label>
            From
            <input type="date" value={form.from} onChange={(e) => setForm({ ...form, from: e.target.value })} />
          </label>
          <label>
            To
            <input type="date" value={form.to} onChange={(e) => setForm({ ...form, to: e.target.value })} />
          </label>
          <label>
            Notes
            <input value={form.notes} onChange={(e) => setForm({ ...form, notes: e.target.value })} />
          </label>
          <div className="row">
            <button className="btn">Generate</button>
          </div>
        </form>
      </div>

      <div className="card">
        <h3>Statements</h3>
        {statements.length ? (
          <table>
            <thead>
              <tr>
                <th>Title</th>
                <th>Dimension</th>
                <th>Period</th>
                <th>Total</th>
                <th>Status</th>
                <th>Actions</th>
              </tr>
            </thead>
            <tbody>
              {statements.map((statement: any) => (
                <tr key={statement.id}>
                  <td>{statement.title}</td>
                  <td>{statement.dimension}</td>
                  <td>
                    {statement.periodStart} → {statement.periodEnd}
                  </td>
                  <td>
                    ${statement.totalAmount} {statement.currency}
                  </td>
                  <td>
                    <span className="pill">{statement.status}</span>
                  </td>
                  <td className="row">
                    {statement.status !== 'ISSUED' && (
                      <button className="btn secondary" onClick={() => issue(statement.id)}>
                        Issue
                      </button>
                    )}
                    <button className="btn secondary" onClick={() => download(statement.id)}>
                      Download
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        ) : (
          <Empty label="No chargeback statements yet." />
        )}
      </div>
    </div>
  )
}
