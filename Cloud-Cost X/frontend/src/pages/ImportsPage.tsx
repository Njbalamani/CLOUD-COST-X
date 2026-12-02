import { FormEvent, useEffect, useState } from 'react'
import client from '../api/client'
import { ErrorState } from '../components/State'

export default function ImportsPage() {
  const [accounts, setAccounts] = useState<any[]>([])
  const [accountId, setAccountId] = useState('')
  const [file, setFile] = useState<File | null>(null)
  const [mode, setMode] = useState('PROVIDER')
  const [result, setResult] = useState<any>(null)
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(false)

  useEffect(() => {
    client.get('/v1/cloud-accounts').then(r => { const list = r.data || []; setAccounts(list); if (list[0]?.id) setAccountId(list[0].id) }).catch(() => {})
  }, [])

  const submit = async (e: FormEvent) => {
    e.preventDefault()
    if (!file || !accountId) { setError('Select an account and a CSV file.'); return }
    setLoading(true); setError('')
    try {
      const fd = new FormData()
      fd.append('file', file)
      fd.append('accountId', accountId)
      fd.append('dataMode', mode)
      const res = await client.post('/v1/ingestion/import', fd, { headers: { 'Content-Type': 'multipart/form-data' } })
      setResult(res.data)
    } catch (e: any) {
      setError(e.response?.data?.message || 'Import failed')
    } finally { setLoading(false) }
  }

  return <div className="grid">
    <div className="card"><h2>Billing CSV Import</h2><p className="muted">Upload CSV to a selected cloud account (import-only). Use DEMO mode only for synthetic/test data.</p>{error && <ErrorState message={error} />}
      <form className="form" onSubmit={submit}>
        <label>Cloud Account<select value={accountId} onChange={e => setAccountId(e.target.value)} required><option value="">Select account</option>{accounts.map((a: any) => <option key={a.id} value={a.id}>{a.displayName} ({a.provider})</option>)}</select></label>
        <label>CSV File<input type="file" accept=".csv,text/csv" onChange={e => setFile(e.target.files?.[0] || null)} required /></label>
        <label>Data Mode<select value={mode} onChange={e => setMode(e.target.value)}><option value="PROVIDER">PROVIDER</option><option value="DEMO">DEMO</option></select></label>
        <button className="btn" disabled={loading}>{loading ? 'Importing...' : 'Upload CSV'}</button>
      </form>
    </div>
    {result && <div className="card"><h3>Import Result</h3><table><tbody><tr><td>ID</td><td>{result.id}</td></tr><tr><td>Status</td><td>{result.status}</td></tr><tr><td>Total</td><td>{result.totalRows}</td></tr><tr><td>Imported</td><td>{result.importedRows}</td></tr><tr><td>Duplicates</td><td>{result.duplicateRows}</td></tr><tr><td>Failed</td><td>{result.failedRows}</td></tr><tr><td>Message</td><td>{result.message}</td></tr></tbody></table></div>}
  </div>
}
