import { FormEvent, useEffect, useState } from 'react'
import client from '../api/client'
import Icon from '../components/Icon'
import SavedViews from '../components/SavedViews'
import { Empty, ErrorState, Loading } from '../components/State'

type Filters = { query: string; scope: string; status: string }

const emptyFilters: Filters = { query: '', scope: '', status: '' }

export default function BudgetsPage() {
  const [items, setItems] = useState<any[]>([])
  const [filters, setFilters] = useState<Filters>(emptyFilters)
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(true)
  const [form, setForm] = useState({
    name: '',
    scope: 'ORGANIZATION',
    period: 'MONTHLY',
    amount: 1000,
    currency: 'USD',
    periodStart: '',
    periodEnd: '',
    thresholds: '50,75,90,100'
  })

  const load = () => {
    setLoading(true)
    client
      .get('/v1/budgets')
      .then((r) => setItems(r.data))
      .catch((e: any) => setError(e.response?.data?.message || 'Failed to load budgets'))
      .finally(() => setLoading(false))
  }

  useEffect(load, [])

  const create = async (e: FormEvent) => {
    e.preventDefault()
    setError('')
    try {
      await client.post('/v1/budgets', form)
      load()
    } catch (e: any) {
      setError(e.response?.data?.message || 'Create failed')
    }
  }

  const act = async (id: string, path: string, body?: any) => {
    try {
      await client.post(`/v1/budgets/${id}/${path}`, body)
      load()
    } catch (e: any) {
      setError(e.response?.data?.message || 'Action failed')
    }
  }

  if (loading) return <Loading />

  const shown = items.filter((budget) => {
    if (filters.scope && String(budget.scope).toUpperCase() !== filters.scope.toUpperCase()) return false
    if (filters.status && String(budget.approvalStatus).toUpperCase() !== filters.status.toUpperCase()) return false
    if (filters.query && !String(budget.name || '').toLowerCase().includes(filters.query.toLowerCase())) return false
    return true
  })

  const totalBudget = shown.reduce((sum, budget) => sum + (Number(budget.amount) || 0), 0)
  const approved = shown.filter((budget) => String(budget.approvalStatus).toUpperCase() === 'APPROVED').length
  const pending = shown.filter((budget) => String(budget.approvalStatus).toUpperCase() !== 'APPROVED').length

  return (
    <div className="grid">
      <div className="card">
        <h2>Budgets</h2>
        {error && <ErrorState message={error} />}
        <form className="form cols2" onSubmit={create}>
          <label>
            Name
            <input value={form.name} onChange={(e) => setForm({ ...form, name: e.target.value })} required />
          </label>
          <label>
            Scope
            <select value={form.scope} onChange={(e) => setForm({ ...form, scope: e.target.value })}>
              <option>ORGANIZATION</option>
              <option>DEPARTMENT</option>
              <option>PROJECT</option>
            </select>
          </label>
          <label>
            Period
            <select value={form.period} onChange={(e) => setForm({ ...form, period: e.target.value })}>
              <option>MONTHLY</option>
              <option>QUARTERLY</option>
              <option>ANNUAL</option>
            </select>
          </label>
          <label>
            Amount
            <input
              type="number"
              value={form.amount}
              onChange={(e) => setForm({ ...form, amount: Number(e.target.value) })}
              required
            />
          </label>
          <label>
            Start
            <input
              type="date"
              value={form.periodStart}
              onChange={(e) => setForm({ ...form, periodStart: e.target.value })}
              required
            />
          </label>
          <label>
            End
            <input
              type="date"
              value={form.periodEnd}
              onChange={(e) => setForm({ ...form, periodEnd: e.target.value })}
              required
            />
          </label>
          <div className="row">
            <button className="btn">Create Budget</button>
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
              placeholder="Budget name"
            />
          </label>
          <label>
            Scope
            <input
              value={filters.scope}
              onChange={(e) => setFilters({ ...filters, scope: e.target.value })}
              placeholder="ORGANIZATION"
            />
          </label>
          <label>
            Status
            <input
              value={filters.status}
              onChange={(e) => setFilters({ ...filters, status: e.target.value })}
              placeholder="APPROVED"
            />
          </label>
        </div>
        <div className="row" style={{ marginTop: 12 }}>
          <button className="btn secondary" onClick={() => setFilters(emptyFilters)}>
            Clear
          </button>
        </div>
        <SavedViews
          resourceType="BUDGETS"
          filters={filters}
          onApply={(incoming) =>
            setFilters({
              query: String(incoming.query || ''),
              scope: String(incoming.scope || ''),
              status: String(incoming.status || '')
            })
          }
        />
      </div>

      <div className="grid cards stat-grid">
        <div className="card stat-card tone-cyan">
          <div className="stat-top">
            <span className="stat-icon">
              <Icon name="wallet" size={18} />
            </span>
          </div>
          <div className="muted">Total Budgeted</div>
          <div className="metric">${totalBudget.toLocaleString()}</div>
          <div className="stat-meta">Across matching budgets</div>
        </div>
        <div className="card stat-card tone-emerald">
          <div className="stat-top">
            <span className="stat-icon">
              <Icon name="shield" size={18} />
            </span>
          </div>
          <div className="muted">Approved</div>
          <div className="metric">{approved}</div>
          <div className="stat-meta">Active guardrails</div>
        </div>
        <div className="card stat-card tone-amber">
          <div className="stat-top">
            <span className="stat-icon">
              <Icon name="clock" size={18} />
            </span>
          </div>
          <div className="muted">Pending Approval</div>
          <div className="metric">{pending}</div>
          <div className="stat-meta">Awaiting review</div>
        </div>
      </div>

      <div className="card">
        {shown.length ? (
          <table>
            <thead>
              <tr>
                <th>Name</th>
                <th>Scope</th>
                <th>Amount</th>
                <th>Period</th>
                <th>Status</th>
                <th>Actions</th>
              </tr>
            </thead>
            <tbody>
              {shown.map((b: any) => (
                <tr key={b.id}>
                  <td>{b.name}</td>
                  <td>{b.scope}</td>
                  <td>
                    ${b.amount} {b.currency}
                  </td>
                  <td>
                    {b.periodStart} → {b.periodEnd}
                  </td>
                  <td>
                    <span className="pill">{b.approvalStatus}</span>
                  </td>
                  <td className="row">
                    <button className="btn secondary" onClick={() => act(b.id, 'submit')}>
                      Submit
                    </button>
                    <button className="btn secondary" onClick={() => act(b.id, 'decision', { decision: 'APPROVE' })}>
                      Approve
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        ) : (
          <Empty label="No budgets match the current filters." />
        )}
      </div>
    </div>
  )
}
