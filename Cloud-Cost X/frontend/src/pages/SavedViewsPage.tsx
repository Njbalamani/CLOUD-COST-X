import { FormEvent, useEffect, useState } from 'react'
import client from '../api/client'
import { Empty, ErrorState, Loading } from '../components/State'

const resourceTypes = [
  'RESOURCES',
  'ACCOUNTS',
  'BILLING',
  'ANALYTICS',
  'BUDGETS',
  'ANOMALIES',
  'FORECASTS',
  'OPTIMIZATIONS',
  'REPORTS'
]

export default function SavedViewsPage() {
  const [items, setItems] = useState<any[]>([])
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(true)
  const [form, setForm] = useState({
    name: '',
    resourceType: 'RESOURCES',
    filters: '{\n  "provider": "AWS"\n}',
    shared: false,
    isDefault: false
  })

  const load = () => {
    setLoading(true)
    client
      .get('/v1/saved-views')
      .then((r) => {
        setItems(r.data)
        setError('')
      })
      .catch((e: any) => setError(e.response?.data?.message || 'Failed to load saved views'))
      .finally(() => setLoading(false))
  }

  useEffect(load, [])

  const create = async (e: FormEvent) => {
    e.preventDefault()
    setError('')
    try {
      JSON.parse(form.filters)
    } catch {
      setError('Filters must be valid JSON')
      return
    }
    try {
      await client.post('/v1/saved-views', form)
      setForm({ ...form, name: '', isDefault: false })
      load()
    } catch (e: any) {
      setError(e.response?.data?.message || 'Failed to save view')
    }
  }

  const setDefault = async (id: string) => {
    try {
      await client.post(`/v1/saved-views/${id}/default`)
      load()
    } catch (e: any) {
      setError(e.response?.data?.message || 'Failed to set default view')
    }
  }

  const remove = async (id: string) => {
    try {
      await client.delete(`/v1/saved-views/${id}`)
      load()
    } catch (e: any) {
      setError(e.response?.data?.message || 'Failed to delete view')
    }
  }

  if (loading) return <Loading />

  return (
    <div className="grid">
      <div className="card">
        <h2>Saved Views</h2>
        {error && <ErrorState message={error} />}
        <form className="form cols2" onSubmit={create}>
          <label>
            Name
            <input value={form.name} onChange={(e) => setForm({ ...form, name: e.target.value })} required />
          </label>
          <label>
            Resource type
            <select
              value={form.resourceType}
              onChange={(e) => setForm({ ...form, resourceType: e.target.value })}
            >
              {resourceTypes.map((type) => (
                <option key={type} value={type}>
                  {type}
                </option>
              ))}
            </select>
          </label>
          <label style={{ gridColumn: '1 / -1' }}>
            Filters (JSON)
            <textarea
              rows={4}
              value={form.filters}
              onChange={(e) => setForm({ ...form, filters: e.target.value })}
            />
          </label>
          <label>
            Shared with organization
            <select value={form.shared ? 'yes' : 'no'} onChange={(e) => setForm({ ...form, shared: e.target.value === 'yes' })}>
              <option value="no">No</option>
              <option value="yes">Yes</option>
            </select>
          </label>
          <label>
            Make default
            <select
              value={form.isDefault ? 'yes' : 'no'}
              onChange={(e) => setForm({ ...form, isDefault: e.target.value === 'yes' })}
            >
              <option value="no">No</option>
              <option value="yes">Yes</option>
            </select>
          </label>
          <div className="row">
            <button className="btn">Save View</button>
          </div>
        </form>
      </div>

      <div className="card">
        <h3>Available Views</h3>
        {items.length ? (
          <table>
            <thead>
              <tr>
                <th>Name</th>
                <th>Type</th>
                <th>Filters</th>
                <th>Visibility</th>
                <th>Default</th>
                <th>Actions</th>
              </tr>
            </thead>
            <tbody>
              {items.map((view: any) => (
                <tr key={view.id}>
                  <td>{view.name}</td>
                  <td>{view.resourceType}</td>
                  <td>
                    <code className="muted">{view.filters}</code>
                  </td>
                  <td>
                    <span className="pill">{view.shared ? 'SHARED' : 'PRIVATE'}</span>
                  </td>
                  <td>{view.isDefault ? 'Yes' : '-'}</td>
                  <td className="row">
                    {view.owned && !view.isDefault && (
                      <button className="btn secondary" onClick={() => setDefault(view.id)}>
                        Set default
                      </button>
                    )}
                    {view.owned && (
                      <button className="btn secondary" onClick={() => remove(view.id)}>
                        Delete
                      </button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        ) : (
          <Empty label="No saved views yet." />
        )}
      </div>
    </div>
  )
}
