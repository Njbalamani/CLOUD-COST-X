import { useEffect, useState } from 'react'
import client from '../api/client'
import { Empty, ErrorState, Loading } from '../components/State'
export default function CompliancePage() {
  const [data,setData]=useState<any>(null); const [error,setError]=useState(''); const [loading,setLoading]=useState(true)
  useEffect(()=>{client.get('/v1/compliance/status').then(r=>setData(r.data)).catch(e=>setError(e.response?.data?.message||'Failed to load compliance status')).finally(()=>setLoading(false))},[])
  if(loading) return <Loading/>; if(error) return <ErrorState message={error}/>; if(!data) return <Empty/>
  return <div className="grid"><div className="grid cards"><div className="card"><div className="muted">Billing Records</div><div className="metric">{data.billingRecords}</div></div><div className="card"><div className="muted">Demo Records</div><div className="metric">{data.demoRecords}</div></div><div className="card"><div className="muted">Credential References</div><div className="metric">{data.credentialReferences}</div></div></div><div className="card"><h2>Compliance Checks</h2>{data.checks?.length?<table><thead><tr><th>Code</th><th>Status</th><th>Evidence</th><th>Remediation</th></tr></thead><tbody>{data.checks.map((c:any)=><tr key={c.code}><td>{c.code}</td><td><span className="pill">{c.status}</span></td><td>{c.evidence}</td><td>{c.remediation}</td></tr>)}</tbody></table>:<Empty/>}</div></div>
}
