import { useEffect, useState } from 'react'
import client from '../api/client'
import SavedViews from '../components/SavedViews'
import { Empty, ErrorState, Loading } from '../components/State'

type Filters = { provider: string; status: string; region: string }

export default function ResourcesPage() {
  const [items, setItems] = useState<any[]>([])
  const [filters, setFilters] = useState<Filters>({ provider: '', status: '', region: '' })
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(true)

  useEffect(() => {
    client
      .get('/v1/resources')
      .then((r) => setItems(r.data.content || r.data || []))
      .catch((e: any) => setError(e.response?.data?.message || 'Failed to load resources'))
      .finally(() => setLoading(false))
  }, [])

  if (loading) return <Loading />
  if (error) return <ErrorState message={error} />

  const shown = items.filter((resource) => {
    if (filters.provider && String(resource.provider).toUpperCase() !== filters.provider.toUpperCase()) return false
    if (filters.status && String(resource.status).toUpperCase() !== filters.status.toUpperCase()) return false
    if (filters.region && String(resource.region || '').toUpperCase() !== filters.region.toUpperCase()) return false
    return true
  })

  return (
    <div className="grid">
      <div className="card">
        <h2>Resource Inventory</h2>
        <div className="form cols2">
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
              placeholder="ACTIVE"
            />
          </label>
          <label>
            Region
            <input
              value={filters.region}
              onChange={(e) => setFilters({ ...filters, region: e.target.value })}
              placeholder="us-east-1"
            />
          </label>
        </div>
        <div className="row" style={{ marginTop: 12 }}>
          <button className="btn secondary" onClick={() => setFilters({ provider: '', status: '', region: '' })}>
            Clear
          </button>
        </div>
        <SavedViews
          resourceType="RESOURCES"
          filters={filters}
          onApply={(incoming) =>
            setFilters({
              provider: String(incoming.provider || ''),
              status: String(incoming.status || ''),
              region: String(incoming.region || '')
            })
          }
        />
      </div>
      <div className="card">
        {shown.length ? (
          <table>
            <thead>
              <tr>
                <th>Name</th>
                <th>Provider</th>
                <th>Type</th>
                <th>Region</th>
                <th>Status</th>
                <th>Source</th>
              </tr>
            </thead>
            <tbody>
              {shown.map((r: any) => (
                <tr key={r.id}>
                  <td>{r.name || r.providerResourceId}</td>
                  <td>{r.provider}</td>
                  <td>{r.resourceType}</td>
                  <td>{r.region || '-'}</td>
                  <td>{r.status}</td>
                  <td>{r.source}</td>
                </tr>
              ))}
            </tbody>
          </table>
        ) : (
          <Empty label="No resources match the current filters." />
        )}
      </div>
    </div>
  )
}
