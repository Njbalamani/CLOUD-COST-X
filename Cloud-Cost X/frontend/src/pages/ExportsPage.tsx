import { FormEvent, useEffect, useState } from 'react'
import client from '../api/client'
import { Empty, ErrorState, Loading } from '../components/State'

export default function ExportsPage() {
  const [datasets, setDatasets] = useState<any[]>([])
  const [exports, setExports] = useState<any[]>([])
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(true)
  const [form, setForm] = useState({ dataset: 'BILLING', format: 'CSV', from: '', to: '', provider: '' })

  const load = () => {
    setLoading(true)
    Promise.all([client.get('/v1/exports/datasets'), client.get('/v1/exports')])
      .then(([d, e]) => {
        setDatasets(d.data)
        setExports(e.data)
        setError('')
      })
      .catch((e: any) => setError(e.response?.data?.message || 'Failed to load exports'))
      .finally(() => setLoading(false))
  }

  useEffect(load, [])

  const generate = async (e: FormEvent) => {
    e.preventDefault()
    setError('')
    const payload: any = { dataset: form.dataset, format: form.format }
    if (form.from) payload.from = form.from
    if (form.to) payload.to = form.to
    if (form.provider) payload.provider = form.provider
    try {
      const res = await client.post('/v1/exports', payload)
      setError(`Exported ${res.data.rowCount} rows from ${res.data.dataset}.`)
      load()
    } catch (e: any) {
      setError(e.response?.data?.message || 'Export failed')
    }
  }

  const download = async (row: any) => {
    try {
      const res = await client.get(`/v1/exports/${row.id}/download`, { responseType: 'blob' })
      const url = URL.createObjectURL(res.data)
      const anchor = document.createElement('a')
      anchor.href = url
      anchor.download = row.fileName || `export-${row.id}`
      anchor.click()
      URL.revokeObjectURL(url)
    } catch (e: any) {
      setError(e.response?.data?.message || 'Download failed')
    }
  }

  if (loading) return <Loading />

  return (
    <div className="grid">
      <div className="card">
        <h2>Export Center</h2>
        {error && <ErrorState message={error} />}
        <form className="form cols2" onSubmit={generate}>
          <label>
            Dataset
            <select value={form.dataset} onChange={(e) => setForm({ ...form, dataset: e.target.value })}>
              {datasets.map((dataset) => (
                <option key={dataset.name} value={dataset.name}>
                  {dataset.name}
                </option>
              ))}
            </select>
          </label>
          <label>
            Format
            <select value={form.format} onChange={(e) => setForm({ ...form, format: e.target.value })}>
              <option value="CSV">CSV</option>
              <option value="JSON">JSON</option>
              <option value="XLS">Excel (XML)</option>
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
            Provider
            <input
              value={form.provider}
              onChange={(e) => setForm({ ...form, provider: e.target.value })}
              placeholder="AWS"
            />
          </label>
          <div className="row">
            <button className="btn">Generate Export</button>
          </div>
        </form>
        {datasets.length > 0 && (
          <p className="muted">
            {datasets.find((dataset) => dataset.name === form.dataset)?.description || ''}
          </p>
        )}
      </div>

      <div className="card">
        <h3>Export History</h3>
        {exports.length ? (
          <table>
            <thead>
              <tr>
                <th>Dataset</th>
                <th>Format</th>
                <th>Rows</th>
                <th>File</th>
                <th>Generated</th>
                <th></th>
              </tr>
            </thead>
            <tbody>
              {exports.map((row: any) => (
                <tr key={row.id}>
                  <td>{row.dataset}</td>
                  <td>{row.format}</td>
                  <td>{row.rowCount}</td>
                  <td>{row.fileName}</td>
                  <td>{new Date(row.generatedAt).toLocaleString()}</td>
                  <td>
                    <button className="btn secondary" onClick={() => download(row)}>
                      Download
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        ) : (
          <Empty label="No exports generated yet." />
        )}
      </div>
    </div>
  )
}
