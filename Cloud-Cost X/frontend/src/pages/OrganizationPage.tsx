import { useEffect, useState } from 'react'
import client from '../api/client'
import { useAuth } from '../context/AuthContext'
import { Empty, ErrorState, Loading } from '../components/State'
export default function OrganizationPage() {
  const { auth } = useAuth(); const orgId = auth?.activeOrganizationId
  const [users,setUsers]=useState<any[]>([]); const [error,setError]=useState(''); const [loading,setLoading]=useState(true)
  useEffect(()=>{if(!orgId){setLoading(false);return}client.get(`/v1/organizations/${orgId}/users`).then(r=>setUsers(r.data.content||r.data||[])).catch(e=>setError(e.response?.data?.message||'Failed to load users')).finally(()=>setLoading(false))},[orgId])
  if(!orgId) return <ErrorState message="Select an organization first."/>
  if(loading) return <Loading/>
  return <div className="grid"><div className="card"><h2>Organization</h2><div className="muted">Active Organization ID: {orgId}</div></div><div className="card"><h3>Users</h3>{error&&<ErrorState message={error}/>}{users.length?<table><thead><tr><th>Name</th><th>Email</th><th>Role</th><th>Active</th></tr></thead><tbody>{users.map((u:any)=><tr key={u.id}><td>{u.fullName}</td><td>{u.email}</td><td>{u.role}</td><td>{String(u.active)}</td></tr>)}</tbody></table>:<Empty label="No users found or insufficient permissions."/>}</div></div>
}
