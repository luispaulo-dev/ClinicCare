import { useEffect, useState } from 'react'
import { CalendarDays, ChevronLeft, ChevronRight } from 'lucide-react'
import api, { apiError } from '../api/client'
import { Card, Loading, PageHeader, StatusPill } from '../components/ui'

type Item={id:string;title:string;startsAt:string;endsAt:string;status:string;room?:string}
const dayStart=(d:Date)=>new Date(d.getFullYear(),d.getMonth(),d.getDate()).toISOString()
const dayEnd=(d:Date)=>new Date(d.getFullYear(),d.getMonth(),d.getDate()+1).toISOString()
export default function StaffSchedulePage(){
 const [day,setDay]=useState(new Date());const [items,setItems]=useState<Item[]>([]);const [loading,setLoading]=useState(true);const [error,setError]=useState('')
 async function load(){setLoading(true);setError('');try{const {data}=await api.get<Item[]>(`/staff/schedule?from=${encodeURIComponent(dayStart(day))}&to=${encodeURIComponent(dayEnd(day))}`);setItems(data)}catch(e){setError(apiError(e))}finally{setLoading(false)}}
 useEffect(()=>{void load()},[day.toDateString()])
 return <><PageHeader title="Agenda de apoio" subtitle="Visualização operacional dos horários e salas, sem dados pessoais dos pacientes." action={<button className="btn btn-secondary" onClick={()=>void load()}>Atualizar</button>}/>{error&&<div className="inline-error">{error}</div>}<div className="calendar-toolbar"><div className="date-nav"><button onClick={()=>setDay(new Date(day.getFullYear(),day.getMonth(),day.getDate()-1))}><ChevronLeft size={18}/></button><strong>{new Intl.DateTimeFormat('pt-BR',{weekday:'long',day:'2-digit',month:'long',year:'numeric'}).format(day)}</strong><button onClick={()=>setDay(new Date(day.getFullYear(),day.getMonth(),day.getDate()+1))}><ChevronRight size={18}/></button></div><button className="btn btn-secondary" onClick={()=>setDay(new Date())}>Hoje</button></div><Card>{loading?<Loading/>:items.length?<div className="agenda-list">{items.map(a=><div className="agenda-item" key={a.id}><div className="agenda-time"><strong>{new Date(a.startsAt).toLocaleTimeString('pt-BR',{hour:'2-digit',minute:'2-digit'})}</strong><span>{new Date(a.endsAt).toLocaleTimeString('pt-BR',{hour:'2-digit',minute:'2-digit'})}</span></div><div className="agenda-color"/><div className="agenda-detail"><strong>{a.title}</strong><span>{a.room?`Sala ${a.room}`:'Sala não informada'}</span></div><StatusPill value={a.status}/></div>)}</div>:<div className="empty-state"><div className="empty-icon"><CalendarDays size={22}/></div><strong>Nenhum horário neste dia</strong><span>Não há atendimentos programados para a data selecionada.</span></div>}</Card></>
}
