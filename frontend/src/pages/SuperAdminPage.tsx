import { useEffect, useState } from 'react'
import { Building2, RefreshCw, ShieldCheck } from 'lucide-react'
import api, { apiError } from '../api/client'
import { useAuth } from '../auth/AuthContext'
import { Button, Card, Loading, StatusPill } from '../components/ui'

type Tenant = { id:string; name:string; email:string; status:string; subscriptionStatus:string; dueDate?:string|null; users:number }
export default function SuperAdminPage() {
  const { user, logout } = useAuth()
  const [tenants,setTenants] = useState<Tenant[]>([])
  const [loading,setLoading] = useState(true)
  const [error,setError] = useState('')
  async function load() { setLoading(true); setError(''); try { const {data}=await api.get<Tenant[]>('/super-admin/tenants'); setTenants(data) } catch(e) { setError(apiError(e)) } finally { setLoading(false) } }
  useEffect(()=>{void load()},[])
  async function changeStatus(t:Tenant,status:string) { if(!confirm(`Alterar o status de ${t.name} para ${status}?`))return; try { await api.patch(`/super-admin/tenants/${t.id}/status`,{status}); await load() } catch(e) { setError(apiError(e)) } }
  return <div className="admin-shell"><header className="admin-header"><div className="brand"><div className="brand-mark"><ShieldCheck size={21}/></div><div><strong>ClinicCare</strong><small>ADMINISTRAÇÃO DA PLATAFORMA</small></div></div><div className="admin-user"><span>{user?.fullName}</span><Button variant="ghost" onClick={()=>void logout()}>Sair</Button></div></header><main className="admin-content"><div className="page-header"><div><span className="eyebrow">PAINEL SUPERADMINISTRADOR</span><h1>Clínicas e assinaturas</h1><p>Gerencie o estado das organizações cadastradas na plataforma.</p></div><Button variant="secondary" onClick={()=>void load()} icon={<RefreshCw size={16}/>}>Atualizar</Button></div>{error&&<div className="inline-error">{error}</div>}{loading?<Loading/>:<Card><div className="card-heading"><div><h2>Organizações cadastradas</h2><p>{tenants.length} clínicas na plataforma</p></div><Building2 size={20}/></div>{tenants.length?<div className="table-wrap"><table><thead><tr><th>Clínica</th><th>Assinatura</th><th>Usuários</th><th>Status</th><th>Vencimento</th><th>Ações</th></tr></thead><tbody>{tenants.map(t=><tr key={t.id}><td><strong className="table-primary">{t.name}</strong><small className="table-secondary">{t.email}</small></td><td>{t.subscriptionStatus}</td><td>{t.users}</td><td><StatusPill value={t.status}/></td><td>{t.dueDate?new Intl.DateTimeFormat('pt-BR').format(new Date(`${t.dueDate}T12:00:00`)):'—'}</td><td><div className="row-actions">{t.status==='ACTIVE'?<Button variant="danger" onClick={()=>void changeStatus(t,'SUSPENDED')}>Suspender</Button>:<Button variant="secondary" onClick={()=>void changeStatus(t,'ACTIVE')}>Reativar</Button>}</div></td></tr>)}</tbody></table></div>:<p>Nenhuma clínica cadastrada.</p>}</Card>}<p className="helper-text">A área superadmin controla o status operacional das clínicas. A cobrança permanece simulada nesta versão.</p></main></div>
}
