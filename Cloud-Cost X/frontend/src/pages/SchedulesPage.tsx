import { FormEvent, useEffect, useState } from 'react'
import client from '../api/client'
import { Empty, ErrorState, Loading } from '../components/State'

const defaultForm = {
  name: '',
  reportType: 'MONTHLY_SPEND',
  format: 'CSV',
  frequency: 'MONTHLY',
  dayOfWeek: 1,
  dayOfMonth: 1,
  recipients: '',
  deliveryChannel: 'NOTIFICATION',
  active: true
}

export default function SchedulesPage() {
  const [items, setItems] = useState<any[]>([])
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [loading, setLoading] = useState(true)
  const [form, setForm] = useState(defaultForm)
  const [editingId, setEditingId] = useState<string | null>(null)

  const load = () => {
    setLoading(true)
    client
      .get('/v1/report-schedules')
      .then((r) => {
        setItems(r.data)
        setError('')
      })
      .catch((e: any) => setError(e.response?.data?.message || 'Failed to load schedules'))
      .finally(() => setLoading(false))
  }

  useEffect(load, [])

  const save = async (e: FormEvent) => {
    e.preventDefault()
    setError('')
    setNotice('')
    try {
      const payload: any = { ...form }
      if (payload.frequency !== 'WEEKLY') delete payload.dayOfWeek
      if (payload.frequency !== 'MONTHLY') delete payload.dayOfMonth
      if (!payload.recipients) delete payload.recipients
      if (editingId) {
        await client.put(`/v1/report-schedules/${editingId}`, payload)
        setNotice('Schedule updated')
      } else {
        await client.post('/v1/report-schedules', payload)
        setNotice('Schedule created')
      }
      setForm(defaultForm)
      setEditingId(null)
      load()
    } catch (e: any) {
      setError(e.response?.data?.message || 'Failed to save schedule')
    }
  }

  const edit = (schedule: any) => {
    setEditingId(schedule.id)
    setForm({
      ...defaultForm,
      name: schedule.name,
      reportType: schedule.reportType,
      format: schedule.format,
      frequency: schedule.frequency,
      dayOfWeek: schedule.dayOfWeek ?? 1,
      dayOfMonth: schedule.dayOfMonth ?? 1,
      recipients: schedule.recipients ?? '',
      deliveryChannel: schedule.deliveryChannel,
      active: schedule.active
    })
  }

  const cancelEdit = () => {
    setEditingId(null)
    setForm(defaultForm)
  }

  const toggle = async (id: string) => {
    setError('')
    try {
      await client.patch(`/v1/report-schedules/${id}/toggle`)
      setNotice('Schedule status updated')
      load()
    } catch (e: any) {
      setError(e.response?.data?.message || 'Failed to update schedule')
    }
  }

  const run = async (id: string) => {
    setError('')
    try {
      const res = await client.post(`/v1/report-schedules/${id}/run`)
      setNotice(`Run ${res.data.status}: ${res.data.message}`)
      load()
    } catch (e: any) {
      setError(e.response?.data?.message || 'Run failed')
    }
  }

  const remove = async (id: string) => {
    setError('')
    try {
      await client.delete(`/v1/report-schedules/${id}`)
      setNotice('Schedule deleted')
      load()
    } catch (e: any) {
      setError(e.response?.data?.message || 'Failed to delete schedule')
    }
  }

  if (loading) return <Loading />

  return (
    <div className="grid">
      <div className="card">
        <h2>{editingId ? 'Edit Scheduled Report' : 'Scheduled Reports'}</h2>
        {error && <ErrorState message={error} />}
        {notice && <div className="muted" style={{ marginBottom: 12 }}>{notice}</div>}
        <form className="form cols2" onSubmit={save}>
          <label>
            Name
            <input value={form.name} onChange={(e) => setForm({ ...form, name: e.target.value })} required />
          </label>
          <label>
            Report type
            <select value={form.reportType} onChange={(e) => setForm({ ...form, reportType: e.target.value })}>
              <option>MONTHLY_SPEND</option>
              <option>DEPARTMENT_EXPENDITURE</option>
              <option>PROJECT_COST</option>
              <option>PROVIDER_COMPARISON</option>
              <option>BUDGET_VARIANCE</option>
              <option>FORECAST</option>
              <option>OPTIMIZATION</option>
            </select>
          </label>
          <label>
            Format
            <select value={form.format} onChange={(e) => setForm({ ...form, format: e.target.value })}>
              <option>CSV</option>
              <option>PDF</option>
            </select>
          </label>
          <label>
            Frequency
            <select value={form.frequency} onChange={(e) => setForm({ ...form, frequency: e.target.value })}>
              <option>DAILY</option>
              <option>WEEKLY</option>
              <option>MONTHLY</option>
            </select>
          </label>
          {form.frequency === 'WEEKLY' && (
            <label>
              Day of week (1=Mon)
              <input
                type="number"
                min={1}
                max={7}
                value={form.dayOfWeek}
                onChange={(e) => setForm({ ...form, dayOfWeek: Number(e.target.value) })}
              />
            </label>
          )}
          {form.frequency === 'MONTHLY' && (
            <label>
              Day of month (1-28)
              <input
                type="number"
                min={1}
                max={28}
                value={form.dayOfMonth}
                onChange={(e) => setForm({ ...form, dayOfMonth: Number(e.target.value) })}
              />
            </label>
          )}
          <label>
            Delivery
            <select
              value={form.deliveryChannel}
              onChange={(e) => setForm({ ...form, deliveryChannel: e.target.value })}
            >
              <option value="NOTIFICATION">In-app notification</option>
              <option value="EMAIL">Email recipients</option>
            </select>
          </label>
          <label>
            Recipients (comma separated)
            <input
              value={form.recipients}
              onChange={(e) => setForm({ ...form, recipients: e.target.value })}
              placeholder="finance@example.com"
              required={form.deliveryChannel === 'EMAIL'}
            />
          </label>
          <div className="row">
            <button className="btn">{editingId ? 'Update Schedule' : 'Create Schedule'}</button>
            {editingId && (
              <button type="button" className="btn secondary" onClick={cancelEdit}>
                Cancel
              </button>
            )}
          </div>
        </form>
      </div>

      <div className="card">
        <h3>Configured Schedules</h3>
        {items.length ? (
          <table>
            <thead>
              <tr>
                <th>Name</th>
                <th>Report</th>
                <th>Frequency</th>
                <th>Next run</th>
                <th>Last run</th>
                <th>Active</th>
                <th>Actions</th>
              </tr>
            </thead>
            <tbody>
              {items.map((schedule: any) => (
                <tr key={schedule.id}>
                  <td>{schedule.name}</td>
                  <td>
                    {schedule.reportType} ({schedule.format})
                  </td>
                  <td>
                    {schedule.frequency}
                    {schedule.frequency === 'WEEKLY' ? ` day ${schedule.dayOfWeek}` : ''}
                    {schedule.frequency === 'MONTHLY' ? ` day ${schedule.dayOfMonth}` : ''}
                  </td>
                  <td>{schedule.nextRunAt ? new Date(schedule.nextRunAt).toLocaleString() : '-'}</td>
                  <td>
                    {schedule.lastStatus || '-'}
                    {schedule.lastMessage ? <div className="muted">{schedule.lastMessage}</div> : null}
                  </td>
                  <td>
                    <span className="pill">{schedule.active ? 'ACTIVE' : 'PAUSED'}</span>
                  </td>
                  <td className="row">
                    <button className="btn secondary" onClick={() => edit(schedule)}>
                      Edit
                    </button>
                    <button className="btn secondary" onClick={() => run(schedule.id)}>
                      Run now
                    </button>
                    <button className="btn secondary" onClick={() => toggle(schedule.id)}>
                      {schedule.active ? 'Pause' : 'Resume'}
                    </button>
                    <button className="btn secondary" onClick={() => remove(schedule.id)}>
                      Delete
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        ) : (
          <Empty label="No scheduled reports configured." />
        )}
      </div>
    </div>
  )
}
