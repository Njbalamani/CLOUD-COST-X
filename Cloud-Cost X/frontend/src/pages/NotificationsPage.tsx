import { useEffect, useState } from 'react'
import client from '../api/client'
import { Empty, ErrorState, Loading } from '../components/State'
export default function NotificationsPage() {
  const [items,setItems]=useState<any[]>([]); const [error,setError]=useState(''); const [loading,setLoading]=useState(true)
  const load=()=>{setLoading(true);client.get('/v1/notifications').then(r=>setItems(r.data.content||r.data||[])).catch(e=>setError(e.response?.data?.message||'Failed to load notifications')).finally(()=>setLoading(false))}
  useEffect(load,[])
  const markRead=async(id:string)=>{try{await client.patch(`/v1/notifications/${id}/read`);load()}catch(e:any){setError(e.response?.data?.message||'Failed to mark read')}}
  if(loading) return <Loading/>
  return <div className="card"><h2>Notifications</h2>{error&&<ErrorState message={error}/>}{items.length?<table><thead><tr><th>Time</th><th>Type</th><th>Title</th><th>Message</th><th>Severity</th><th></th></tr></thead><tbody>{items.map((n:any)=><tr key={n.id}><td>{n.createdAt||'-'}</td><td>{n.type}</td><td>{n.title}</td><td>{n.message}</td><td><span className="pill">{n.severity}</span></td><td>{!n.readAt&&<button className="btn secondary" onClick={()=>markRead(n.id)}>Mark read</button>}</td></tr>)}</tbody></table>:<Empty label="No notifications found."/>}</div>
}
