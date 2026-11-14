import { NavLink, Outlet, useLocation } from 'react-router-dom'
import { Activity, CalendarDays, ChartNoAxesCombined, ClipboardList, CreditCard, LayoutDashboard, LogOut, Menu, Settings, Users, UserRound, Bell, Building2, ChevronDown, X, BookOpen, Layers, WalletCards, Moon, Sun, CircleDollarSign } from 'lucide-react'
import type { LucideIcon } from 'lucide-react'
import { useAuth } from '../auth/AuthContext'
import { ReactNode, useEffect, useMemo, useState } from 'react'
import api, { apiError } from '../api/client'
import { getVisibleNavigation } from '../auth/roleAccess'

export default function AppLayout() {
  const { user, clinicName, logout, features, soloMode } = useAuth()
  const [open, setOpen] = useState(false)
  const [workspaceOpen, setWorkspaceOpen] = useState(false)
  const [theme, setTheme] = useState<'light'|'dark'>(() => localStorage.getItem('cliniccare.theme') === 'dark' ? 'dark' : 'light')
  const [profilePhotoUrl,setProfilePhotoUrl] = useState<string|null>(null)
  const location = useLocation()
  useEffect(() => { document.documentElement.dataset.theme = theme; localStorage.setItem('cliniccare.theme', theme) }, [theme])
  useEffect(() => {
    let active = true
    let currentUrl: string | null = null
    const loadPhoto = async () => {
      if (!user?.id) { setProfilePhotoUrl(null); return }
      try {
        const { data } = await api.get('/profile/photo', { responseType: 'blob' })
        const nextUrl = URL.createObjectURL(data)
        if (!active) { URL.revokeObjectURL(nextUrl); return }
        if (currentUrl) URL.revokeObjectURL(currentUrl)
        currentUrl = nextUrl
        setProfilePhotoUrl(nextUrl)
      } catch {
        if (active) setProfilePhotoUrl(null)
      }
    }
    void loadPhoto()
    const refresh = () => void loadPhoto()
    window.addEventListener('cliniccare:profile-photo-updated', refresh)
    return () => { active = false; window.removeEventListener('cliniccare:profile-photo-updated', refresh); if (currentUrl) URL.revokeObjectURL(currentUrl) }
  }, [user?.id])
  const { links: visibleLinks, management: visibleManagement } = useMemo(() => getVisibleNavigation(user, features, soloMode), [user, features, soloMode])
  const activeTitle = [...visibleLinks, ...visibleManagement].find(l => l.end ? location.pathname === l.to : location.pathname.startsWith(l.to))?.label || 'ClinicCare'
  return <div className="app-shell">
    <aside id="app-sidebar" aria-label="Navegação principal" className={`sidebar ${open ? 'sidebar-open' : ''}`}>
      <div className="brand-row"><NavLink className="brand brand-link" to="/app" end aria-label="ClinicCare - ir para Visão geral" onClick={() => setOpen(false)}><div className="brand-mark"><Activity size={21}/></div><div><strong>ClinicCare</strong><small>GESTÃO CLÍNICA</small></div></NavLink><button className="mobile-close" onClick={() => setOpen(false)} aria-label="Fechar menu"><X size={18}/></button></div>
      <div className="workspace-switch-wrap"><button type="button" className="clinic-switch clinic-switch-button" onClick={() => setWorkspaceOpen(v => !v)} aria-expanded={workspaceOpen}><div className="clinic-avatar"><Building2 size={17}/></div><div className="clinic-name"><strong>{clinicName || 'Minha clínica'}</strong><small>{soloMode?'Autônomo sem equipe · abrir opções':'Clínica atual · abrir opções'}</small></div><ChevronDown className={workspaceOpen?'workspace-chevron open':'workspace-chevron'} size={15}/></button>{workspaceOpen&&<div className="workspace-menu"><span className="eyebrow">CLÍNICA ATUAL</span><strong>{clinicName || 'Minha clínica'}</strong><p>{soloMode?'Este espaço está no modo Autônomo sem equipe. Você é o único profissional e responsável pela agenda e pelos atendimentos.':'Este é o workspace da sua conta: pacientes, equipe, agenda, prontuários e financeiro pertencem a esta clínica.'}</p><div className="workspace-explanation">{soloMode?<><b>Atendimento individual.</b> O sistema não disponibiliza convites ou cadastro de funcionários neste modo. Sua disponibilidade profissional pode ser ajustada em Meu perfil.</>:<><b>Clínica e unidade são coisas diferentes.</b> Uma unidade é uma filial dentro desta mesma clínica e compartilha os dados e a equipe do workspace. Para alternar entre empresas diferentes, a conta precisaria estar vinculada a mais de uma clínica; hoje cada usuário possui vínculo com uma única clínica.</>}</div>{['CLINIC_OWNER','CLINIC_ADMIN'].includes(user?.role||'')&&<><NavLink to="/app/configuracoes" onClick={()=>setWorkspaceOpen(false)}>Gerenciar dados da clínica →</NavLink><NavLink to="/app/cadastros?tab=units" onClick={()=>setWorkspaceOpen(false)}>Gerenciar unidades (filiais) →</NavLink></>}</div>}</div>
      <nav className="side-nav"><span className="nav-label">MENU PRINCIPAL</span>{visibleLinks.map(l => <NavLink key={l.to} to={l.to} end={l.end} onClick={() => setOpen(false)} className={({isActive}) => `nav-link ${isActive?'active':''}`}><l.icon size={18}/><span>{l.label}</span></NavLink>)}
        {visibleManagement.length>0&&<><span className="nav-label nav-label-spaced">GESTÃO</span>{visibleManagement.map(l => <NavLink key={l.to} to={l.to} onClick={() => setOpen(false)} className={({isActive}) => `nav-link ${isActive?'active':''}`}><l.icon size={18}/><span>{l.label}</span></NavLink>)}</>}
      </nav>
      <div className="sidebar-bottom"><div className="help-card"><div className="help-icon"><BookOpen size={17}/></div><strong>Precisa de ajuda?</strong><span>Fale com o suporte da sua clínica ou consulte o manual interno.</span></div><button className="logout-button" onClick={() => void logout()}><LogOut size={17}/> Sair da conta</button></div>
    </aside>
    {open && <div className="sidebar-scrim" onClick={() => setOpen(false)}/>}
    <main className="main-area"><header className="topbar"><button className="mobile-menu" onClick={() => setOpen(true)} aria-label="Abrir menu" aria-expanded={open} aria-controls="app-sidebar"><Menu size={20}/></button><div className="breadcrumb">ClinicCare <span>/</span> <strong>{activeTitle}</strong></div><div className="topbar-right"><button className="top-icon theme-toggle" onClick={() => setTheme(theme === 'dark' ? 'light' : 'dark')} aria-label={theme === 'dark' ? 'Ativar tema claro' : 'Ativar tema escuro'} title={theme === 'dark' ? 'Tema claro' : 'Tema escuro'}>{theme === 'dark' ? <Sun size={18}/> : <Moon size={18}/>}</button><NavLink className="top-icon" to="/app/notificacoes" aria-label="Notificações"><Bell size={18}/></NavLink><NavLink className="user-menu" to="/app/perfil" title="Abrir meu perfil"><div className="user-avatar">{profilePhotoUrl?<img src={profilePhotoUrl} alt="Foto do perfil"/>:user?.fullName?.slice(0,1).toUpperCase()}</div><div><strong>{user?.fullName}</strong><small>{soloMode&&user?.role==='CLINIC_OWNER'?'Autônomo':roleName(user?.role || '')} · Meu perfil</small></div></NavLink></div></header><div className="page-content"><Outlet/></div></main>
  </div>
}
function roleName(role: string) { return ({CLINIC_OWNER:'Proprietário',CLINIC_ADMIN:'Administrador',COORDINATOR:'Coordenação',THERAPIST:'Terapeuta',RECEPTIONIST:'Recepção',STAFF:'Equipe de apoio'} as Record<string,string>)[role] || role }
type PortalClinicOption = { tenantId: string; clinicName: string; patientId: string; current: boolean }
export function PortalLayout({ children }: { children?: ReactNode }) {
 const { user, logout, clinicName, switchPortalClinic } = useAuth()
 const [clinics,setClinics] = useState<PortalClinicOption[]>([])
 const [switching,setSwitching] = useState(false)
 const [clinicError,setClinicError] = useState('')
 const [clinicMessage,setClinicMessage] = useState('')
 const [loadingClinics,setLoadingClinics] = useState(false)
 const loadClinics = async () => {
  setLoadingClinics(true);setClinicError('')
  try { const {data}=await api.get<PortalClinicOption[]>('/portal/clinics');setClinics(data||[]) }
  catch (e) { setClinicError(apiError(e)) }
  finally { setLoadingClinics(false) }
 }
 useEffect(()=>{if(user?.role==='PATIENT')void loadClinics()},[user?.id,user?.tenantId,user?.role])
 async function changeClinic(tenantId:string){
  if(!tenantId||tenantId===user?.tenantId)return
  setSwitching(true);setClinicError('');setClinicMessage('')
  try { await switchPortalClinic(tenantId);setClinicMessage('Clínica alterada. Seus atendimentos e documentos agora exibem somente os dados deste vínculo.');await loadClinics() }
  catch(e){setClinicError(apiError(e))}finally{setSwitching(false)}
 }
 return <div className="portal-shell"><header className="portal-header"><NavLink className="brand brand-link" to="/portal" aria-label="ClinicCare - início do portal"><div className="brand-mark"><Activity size={20}/></div><strong>ClinicCare</strong></NavLink><div className="portal-clinic-context"><label htmlFor="portal-clinic-select">CLÍNICA ATIVA</label><select id="portal-clinic-select" value={user?.tenantId||''} disabled={switching||loadingClinics||clinics.length===0} onChange={e=>void changeClinic(e.target.value)} aria-label="Selecionar clínica"><option value={user?.tenantId||''}>{clinicName||'Selecione uma clínica'}</option>{clinics.filter(c=>c.tenantId!==user?.tenantId).map(c=><option key={c.tenantId} value={c.tenantId}>{c.clinicName}</option>)}</select><small className="portal-linking-note">Para adicionar outra clínica, solicite à recepção que confirme seu cadastro e aprove o vínculo.</small></div><div className="portal-user"><span>{user?.fullName}</span><button className="icon-btn" onClick={() => void logout()} aria-label="Sair da conta"><LogOut size={17}/></button></div></header>
 {clinicError&&<div className="portal-context-alert error" role="alert">{clinicError}</div>}{clinicMessage&&<div className="portal-context-alert success" role="status">{clinicMessage}</div>}
 {children || <Outlet/>}</div>
}
