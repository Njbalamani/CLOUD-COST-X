import { useEffect, useState } from 'react'
import client from '../api/client'
import { Empty, ErrorState, Loading } from '../components/State'
export default function AuditPage() {
  const [items,setItems]=useState<any[]>([]); const [error,setError]=useState(''); const [loading,setLoading]=useState(true)
  useEffect(()=>{client.get('/v1/audit/logs').then(r=>setItems(r.data.content||r.data||[])).catch(e=>setError(e.response?.data?.message||'Failed to load audit logs')).finally(()=>setLoading(false))},[])
  if(loading) return <Loading/>; if(error) return <ErrorState message={error}/>
  return <div className="card"><h2>Audit Logs</h2>{items.length?<table><thead><tr><th>Time</th><th>User</th><th>Action</th><th>Entity</th><th>Details</th></tr></thead><tbody>{items.map((l:any)=><tr key={l.id}><td>{l.createdAt}</td><td>{l.userEmail}</td><td>{l.action}</td><td>{l.entityType} {l.entityId}</td><td>{l.details}</td></tr>)}</tbody></table>:<Empty label="No audit logs found."/>}</div>
}
