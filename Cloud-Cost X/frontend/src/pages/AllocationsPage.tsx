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

export default function AllocationsPage() {
  const [rules, setRules] = useState<any[]>([])
  const [allocations, setAllocations] = useState<any[]>([])
  const [summary, setSummary] = useState<any>(null)
  const [breakdown, setBreakdown] = useState<any>(null)
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(true)
  const [tagKey, setTagKey] = useState('environment')
  const [applying, setApplying] = useState(false)
  const [applyForm, setApplyForm] = useState({ from: '', to: '', overwrite: true })
  const [form, setForm] = useState({
    name: '',
    description: '',
    tagKey: '',
    tagValue: '',
    provider: '',
    serviceName: '',
    targetProjectId: '',
    targetDepartmentId: '',
    targetCostCenterId: '',
    priority: 100,
    active: true
  })

  const load = () => {
    setLoading(true)
    Promise.all([
      client.get('/v1/allocations/rules'),
      client.get('/v1/allocations'),
      client.get('/v1/allocations/summary'),
      client.get('/v1/allocations/tag-breakdown', { params: { tagKey } })
    ])
      .then(([r, a, s, b]) => {
        setRules(r.data)
        setAllocations(a.data)
        setSummary(s.data)
        setBreakdown(b.data)
        setError('')
      })
      .catch((e: any) => setError(e.response?.data?.message || 'Failed to load allocations'))
      .finally(() => setLoading(false))
  }

  useEffect(load, [])

  const createRule = async (e: FormEvent) => {
    e.preventDefault()
    setError('')
    const payload: any = { ...form }
    ;['tagKey', 'tagValue', 'provider', 'serviceName', 'description', 'targetProjectId', 'targetDepartmentId', 'targetCostCenterId'].forEach(
      (key) => {
        if (!payload[key]) delete payload[key]
      }
    )
    try {
      await client.post('/v1/allocations/rules', payload)
      setForm({ ...form, name: '', description: '', tagKey: '', tagValue: '', serviceName: '' })
      load()
    } catch (e: any) {
      setError(e.response?.data?.message || 'Failed to create allocation rule')
    }
  }

  const removeRule = async (id: string) => {
    try {
      await client.delete(`/v1/allocations/rules/${id}`)
      load()
    } catch (e: any) {
      setError(e.response?.data?.message || 'Failed to delete rule')
    }
  }

  const applyRules = async () => {
    setApplying(true)
    setError('')
    try {
      const payload: any = { overwrite: applyForm.overwrite }
      if (applyForm.from) payload.from = applyForm.from
      if (applyForm.to) payload.to = applyForm.to
      const res = await client.post('/v1/allocations/apply', payload)
      setError(`Applied: ${res.data.matched} of ${res.data.scanned} records matched, $${res.data.allocatedAmount} allocated.`)
      load()
    } catch (e: any) {
      setError(e.response?.data?.message || 'Failed to apply rules')
    } finally {
      setApplying(false)
    }
  }

  const reloadBreakdown = async () => {
    try {
      const res = await client.get('/v1/allocations/tag-breakdown', { params: { tagKey } })
      setBreakdown(res.data)
    } catch (e: any) {
      setError(e.response?.data?.message || 'Failed to load tag breakdown')
    }
  }

  if (loading) return <Loading />

  const breakdownChart = (breakdown?.items || [])
    .slice(0, 6)
    .map((item: any) => ({ label: String(item.tagValue || 'Untagged'), amount: Number(item.amount) || 0 }))

  return (
    <div className="grid">
      <div className="card">
        <h2>Cost Allocation</h2>
        {error && <ErrorState message={error} />}
        {summary && (
          <div className="grid cards stat-grid">
            <div className="card stat-card tone-cyan">
              <div className="stat-top">
                <span className="stat-icon">
                  <Icon name="coin" size={18} />
                </span>
              </div>
              <div className="muted">Total Cost</div>
              <div className="metric">${summary.totalAmount}</div>
              <div className="stat-meta">Costs in scope</div>
            </div>
            <div className="card stat-card tone-emerald">
              <div className="stat-top">
                <span className="stat-icon">
                  <Icon name="shield" size={18} />
                </span>
              </div>
              <div className="muted">Allocated</div>
              <div className="metric">${summary.allocatedAmount}</div>
              <div className="stat-meta">Owned by a target</div>
            </div>
            <div className="card stat-card tone-amber">
              <div className="stat-top">
                <span className="stat-icon">
                  <Icon name="alert" size={18} />
                </span>
              </div>
              <div className="muted">Unallocated</div>
              <div className="metric">${summary.unallocatedAmount}</div>
              <div className="stat-meta">Needs a rule</div>
            </div>
            <div className="card stat-card tone-violet">
              <div className="stat-top">
                <span className="stat-icon">
                  <Icon name="pie" size={18} />
                </span>
              </div>
              <div className="muted">Allocated %</div>
              <div className="metric">{summary.allocatedPct}%</div>
              <div className="progress">
                <span style={{ width: `${Math.min(100, Math.max(0, Number(summary.allocatedPct) || 0))}%` }} />
              </div>
              <div className="stat-meta">Coverage of total spend</div>
            </div>
          </div>
        )}
        <div className="form cols2" style={{ marginTop: 12 }}>
          <label>
            Apply from
            <input type="date" value={applyForm.from} onChange={(e) => setApplyForm({ ...applyForm, from: e.target.value })} />
          </label>
          <label>
            Apply to
            <input type="date" value={applyForm.to} onChange={(e) => setApplyForm({ ...applyForm, to: e.target.value })} />
          </label>
          <label>
            Overwrite existing
            <select
              value={applyForm.overwrite ? 'yes' : 'no'}
              onChange={(e) => setApplyForm({ ...applyForm, overwrite: e.target.value === 'yes' })}
            >
              <option value="yes">Yes</option>
              <option value="no">No</option>
            </select>
          </label>
        </div>
        <div className="row" style={{ marginTop: 12 }}>
          <button className="btn" onClick={applyRules} disabled={applying}>
            {applying ? 'Applying...' : 'Apply Rules'}
          </button>
        </div>
      </div>

      <div className="card">
        <h3>Allocation Rules</h3>
        <form className="form cols2" onSubmit={createRule}>
          <label>
            Name
            <input value={form.name} onChange={(e) => setForm({ ...form, name: e.target.value })} required />
          </label>
          <label>
            Provider
            <input
              value={form.provider}
              onChange={(e) => setForm({ ...form, provider: e.target.value })}
              placeholder="AWS"
            />
          </label>
          <label>
            Tag key
            <input
              value={form.tagKey}
              onChange={(e) => setForm({ ...form, tagKey: e.target.value })}
              placeholder="environment"
            />
          </label>
          <label>
            Tag value
            <input
              value={form.tagValue}
              onChange={(e) => setForm({ ...form, tagValue: e.target.value })}
              placeholder="production"
            />
          </label>
          <label>
            Service
            <input
              value={form.serviceName}
              onChange={(e) => setForm({ ...form, serviceName: e.target.value })}
              placeholder="AmazonEC2"
            />
          </label>
          <label>
            Target project ID
            <input
              value={form.targetProjectId}
              onChange={(e) => setForm({ ...form, targetProjectId: e.target.value })}
            />
          </label>
          <label>
            Target department ID
            <input
              value={form.targetDepartmentId}
              onChange={(e) => setForm({ ...form, targetDepartmentId: e.target.value })}
            />
          </label>
          <label>
            Target cost center ID
            <input
              value={form.targetCostCenterId}
              onChange={(e) => setForm({ ...form, targetCostCenterId: e.target.value })}
            />
          </label>
          <label>
            Priority
            <input
              type="number"
              value={form.priority}
              onChange={(e) => setForm({ ...form, priority: Number(e.target.value) })}
            />
          </label>
          <label>
            Description
            <input value={form.description} onChange={(e) => setForm({ ...form, description: e.target.value })} />
          </label>
          <div className="row">
            <button className="btn">Create Rule</button>
          </div>
        </form>
        {rules.length ? (
          <table>
            <thead>
              <tr>
                <th>Name</th>
                <th>Match</th>
                <th>Target</th>
                <th>Priority</th>
                <th></th>
              </tr>
            </thead>
            <tbody>
              {rules.map((rule: any) => (
                <tr key={rule.id}>
                  <td>{rule.name}</td>
                  <td>
                    {[rule.provider, rule.serviceName, rule.tagKey && `${rule.tagKey}=${rule.tagValue || '*'}`]
                      .filter(Boolean)
                      .join(' / ') || 'Any'}
                  </td>
                  <td>
                    {[rule.targetProjectId && 'Project', rule.targetDepartmentId && 'Department', rule.targetCostCenterId && 'Cost Center']
                      .filter(Boolean)
                      .join(' / ') || '-'}
                  </td>
                  <td>{rule.priority}</td>
                  <td>
                    <button className="btn secondary" onClick={() => removeRule(rule.id)}>
                      Delete
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        ) : (
          <Empty label="No allocation rules yet." />
        )}
      </div>

      <div className="card">
        <h3>Tag Breakdown</h3>
        <div className="row">
          <label>
            Tag key
            <input value={tagKey} onChange={(e) => setTagKey(e.target.value)} />
          </label>
          <button className="btn secondary" onClick={reloadBreakdown}>
            Refresh
          </button>
        </div>
        {breakdownChart.length > 0 && (
          <div style={{ marginTop: 14 }}>
            <ResponsiveContainer width="100%" height={250}>
              <BarChart data={breakdownChart} barCategoryGap={30}>
                <defs>
                  <linearGradient id="allocationGradient" x1="0" y1="0" x2="0" y2="1">
                    <stop offset="0%" stopColor="#38e1ff" stopOpacity={0.95} />
                    <stop offset="100%" stopColor="#8b5cf6" stopOpacity={0.45} />
                  </linearGradient>
                </defs>
                <CartesianGrid strokeDasharray="4 8" vertical={false} stroke="rgba(120,160,220,.14)" />
                <XAxis dataKey="label" stroke="#8ea2c4" tickLine={false} axisLine={false} />
                <YAxis stroke="#8ea2c4" tickLine={false} axisLine={false} />
                <Tooltip cursor={{ fill: 'rgba(56,225,255,.06)' }} contentStyle={chartTooltip} />
                <Bar dataKey="amount" fill="url(#allocationGradient)" radius={[10, 10, 4, 4]} animationDuration={1100} />
              </BarChart>
            </ResponsiveContainer>
          </div>
        )}
        {breakdown && breakdown.items?.length ? (
          <table>
            <thead>
              <tr>
                <th>Tag value</th>
                <th>Amount</th>
                <th>Records</th>
              </tr>
            </thead>
            <tbody>
              {breakdown.items.map((item: any) => (
                <tr key={item.tagValue}>
                  <td>{item.tagValue}</td>
                  <td>${item.amount}</td>
                  <td>{item.recordCount}</td>
                </tr>
              ))}
            </tbody>
          </table>
        ) : (
          <Empty label="No tagged costs for this key." />
        )}
      </div>

      <div className="card">
        <h3>Allocations</h3>
        {allocations.length ? (
          <table>
            <thead>
              <tr>
                <th>Billing record</th>
                <th>Project</th>
                <th>Department</th>
                <th>Cost center</th>
                <th>Amount</th>
                <th>%</th>
              </tr>
            </thead>
            <tbody>
              {allocations.map((item: any) => (
                <tr key={item.id}>
                  <td>{item.billingRecordId}</td>
                  <td>{item.projectId || '-'}</td>
                  <td>{item.departmentId || '-'}</td>
                  <td>{item.costCenterId || '-'}</td>
                  <td>${item.allocatedAmount}</td>
                  <td>{item.percentage}</td>
                </tr>
              ))}
            </tbody>
          </table>
        ) : (
          <Empty label="No allocations computed yet." />
        )}
      </div>
    </div>
  )
}
