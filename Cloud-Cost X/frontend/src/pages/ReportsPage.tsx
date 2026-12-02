import { FormEvent, useEffect, useState } from 'react'
import client from '../api/client'
import { Empty, ErrorState, Loading } from '../components/State'
export default function ReportsPage() {
  const [items,setItems]=useState<any[]>([]); const [error,setError]=useState(''); const [loading,setLoading]=useState(true)
  const [form,setForm]=useState({reportType:'MONTHLY_SPEND',from:'',to:'',format:'CSV'})
  const load=()=>{setLoading(true);client.get('/v1/reports').then(r=>setItems(r.data)).catch(e=>setError(e.response?.data?.message||'Failed to load reports')).finally(()=>setLoading(false))}
  useEffect(load,[])
  const generate=async(e:FormEvent)=>{e.preventDefault();try{await client.post('/v1/reports/generate',form);load()}catch(e:any){setError(e.response?.data?.message||'Generate failed')}}
  const download=async(id:string)=>{try{const res=await client.get(`/v1/reports/${id}/download`,{responseType:'blob'});const url=URL.createObjectURL(res.data);const a=document.createElement('a');a.href=url;a.download=`report-${id}.${form.format.toLowerCase()}`;a.click();URL.revokeObjectURL(url)}catch(e:any){setError(e.response?.data?.message||'Download failed')}}
  if(loading) return <Loading/>
  return <div className="grid"><div className="card"><h2>Reports</h2>{error&&<ErrorState message={error}/>}<form className="form cols2" onSubmit={generate}><label>Type<select value={form.reportType} onChange={e=>setForm({...form,reportType:e.target.value})}><option>MONTHLY_SPEND</option><option>DEPARTMENT_EXPENDITURE</option><option>PROJECT_COST</option><option>PROVIDER_COMPARISON</option><option>BUDGET_VARIANCE</option><option>FORECAST</option><option>OPTIMIZATION</option></select></label><label>Format<select value={form.format} onChange={e=>setForm({...form,format:e.target.value})}><option>CSV</option><option>PDF</option></select></label><label>From<input type="date" value={form.from} onChange={e=>setForm({...form,from:e.target.value})}/></label><label>To<input type="date" value={form.to} onChange={e=>setForm({...form,to:e.target.value})}/></label><div className="row"><button className="btn">Generate Report</button></div></form></div><div className="card">{items.length?<table><thead><tr><th>Title</th><th>Type</th><th>Period</th><th>Format</th><th></th></tr></thead><tbody>{items.map((r:any)=><tr key={r.id}><td>{r.title}</td><td>{r.reportType}</td><td>{r.periodStart} → {r.periodEnd}</td><td>{r.format}</td><td><button className="btn secondary" onClick={()=>download(r.id)}>Download</button></td></tr>)}</tbody></table>:<Empty label="No reports found."/>}</div></div>
}
