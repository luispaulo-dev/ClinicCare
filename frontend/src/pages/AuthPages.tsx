import { FormEvent, ReactNode, useEffect, useState } from 'react'
import { Link, Navigate, useLocation, useNavigate, useSearchParams } from 'react-router-dom'
import { Activity, ArrowRight, Moon, ShieldCheck, Stethoscope, Sun } from 'lucide-react'
import { useAuth } from '../auth/AuthContext'
import api, { apiError } from '../api/client'
import { Button, ErrorText } from '../components/ui'

export function LoginPage() {
  const { user, login } = useAuth(); const navigate = useNavigate(); const location = useLocation()
  const [email,setEmail]=useState(''); const [password,setPassword]=useState(''); const [error,setError]=useState(''); const [info,setInfo]=useState(''); const [needsConfirmation,setNeedsConfirmation]=useState(false); const [busy,setBusy]=useState(false); const [resending,setResending]=useState(false)
  if (user) return <Navigate to={user.role==='PATIENT'?'/portal':user.role==='SUPER_ADMIN'?'/admin':'/app'} replace/>
  async function submit(e:FormEvent){e.preventDefault();if(busy)return;setError('');setInfo('');setNeedsConfirmation(false);setBusy(true);try{await login(email,password);const saved=localStorage.getItem('cliniccare.user');const u=saved?JSON.parse(saved):null;const home=u?.role==='PATIENT'?'/portal':u?.role==='SUPER_ADMIN'?'/admin':'/app';const from=(location.state as {from?:string}|null)?.from;const safeFrom=from&&from.startsWith('/')&&!from.startsWith('//')&&from!=='/login'?from:null;const compatible=!safeFrom||(u?.role==='PATIENT'?safeFrom.startsWith('/portal'):u?.role==='SUPER_ADMIN'?safeFrom.startsWith('/admin'):safeFrom.startsWith('/app'));navigate(compatible&&safeFrom?safeFrom:home)}catch(err){setError(apiError(err));if((err as {response?:{status?:number}})?.response?.status===403)setNeedsConfirmation(true)}finally{setBusy(false)}}
  async function resend(){if(resending||!email.trim())return;setResending(true);setError('');try{const {data}=await api.post<{mensagem:string}>('/auth/resend-confirmation',{email:email.trim()});setInfo(data.mensagem);setNeedsConfirmation(false)}catch(err){setError(apiError(err))}finally{setResending(false)}}
  return <AuthFrame eyebrow="BEM-VINDO DE VOLTA" title="Entre na sua conta" subtitle="Acesse sua clínica e continue de onde parou."><form className="auth-form" onSubmit={submit}><label className="field"><span>E-mail</span><input type="email" autoComplete="username" required value={email} onChange={e=>setEmail(e.target.value)} placeholder="seuemail@clinica.com.br"/></label><label className="field"><span>Senha</span><input type="password" autoComplete="current-password" required value={password} onChange={e=>setPassword(e.target.value)} placeholder="Digite sua senha"/></label>{error&&<ErrorText>{error}</ErrorText>}{info&&<div className="auth-success"><ShieldCheck size={17}/><span>{info}</span></div>}{needsConfirmation&&<Button type="button" variant="secondary" disabled={resending} onClick={()=>void resend()}>{resending?'Enviando...':'Reenviar e-mail de confirmação'}</Button>}<Button type="submit" disabled={busy}> {busy?'Entrando...':'Entrar na plataforma'} <ArrowRight size={17}/></Button><div className="auth-note"><ShieldCheck size={15}/> Seus dados são protegidos por autenticação segura.</div></form><div className="auth-footer">Ainda não tem uma clínica? <Link to="/cadastro">Criar conta gratuita</Link></div></AuthFrame>
}

export function RegisterPage(){
 const {user,register,logout}=useAuth();const navigate=useNavigate();const [searchParams]=useSearchParams();
 // Token capturado uma única vez, na montagem: a sessão do proprietário pode
 // restaurar depois do primeiro render e disparar novo render; se o token
 // fosse relido do hash a cada render, ele já teria sido limpo da URL e a
 // página redirecionaria para /app sem mostrar o convite.
 const [invitationToken]=useState(()=>(typeof window!=='undefined'?new URLSearchParams(window.location.hash.replace(/^#/,'' )).get('convite'):null)||searchParams.get('convite')||'');
 useEffect(()=>{if(typeof window!=='undefined'&&window.location.hash.includes('convite='))window.history.replaceState(null,'',window.location.pathname+window.location.search)},[]);
 const [accountType,setAccountType]=useState(invitationToken?'EMPLOYEE':'OWNER');
 const [clinics,setClinics]=useState<{name:string;slug:string}[]>([]);
 const [invitation,setInvitation]=useState<{clinicName:string;role:string;expiresAt:string}|null>(null);
 const [clinicName,setClinicName]=useState('');const [clinicSlug,setClinicSlug]=useState('');
 const [specialtyCode,setSpecialtyCode]=useState('FISIO');const [workDays,setWorkDays]=useState(['MONDAY','TUESDAY','WEDNESDAY','THURSDAY','FRIDAY']);const [workStartTime,setWorkStartTime]=useState('09:00');const [workEndTime,setWorkEndTime]=useState('18:00');
 const [fullName,setFullName]=useState('');const [email,setEmail]=useState('');const [portalLinkCode,setPortalLinkCode]=useState('');const [phone,setPhone]=useState('');const [password,setPassword]=useState('');const [termsAccepted,setTermsAccepted]=useState(false);const [error,setError]=useState('');const [success,setSuccess]=useState('');const [pendingStatus,setPendingStatus]=useState('');const [resendInfo,setResendInfo]=useState('');const [resending,setResending]=useState(false);const [busy,setBusy]=useState(false);
 useEffect(()=>{
  let active=true;
  setInvitation(null);setError('');setAccountType(invitationToken?'EMPLOYEE':'OWNER');
  if(invitationToken){
   setAccountType('EMPLOYEE');
   api.get(`/auth/invitations/${encodeURIComponent(invitationToken)}`).then(({data})=>{if(active)setInvitation(data)}).catch(err=>{if(active)setError(apiError(err))});
  } else {
   api.get('/auth/clinics').then(({data})=>{if(active)setClinics(data||[])}).catch(()=>{if(active)setClinics([])});
  }
  return()=>{active=false};
 },[invitationToken]);
 const roleNames:Record<string,string>={CLINIC_ADMIN:'Administrador da clínica',COORDINATOR:'Coordenação',THERAPIST:'Terapeuta',RECEPTIONIST:'Recepção',STAFF:'Apoio'};
 // Um convite pode ser aberto no mesmo navegador em que o proprietário está logado.
 // Não redirecionar silenciosamente para /app: oferecer a troca explícita de sessão.
 if(user && invitationToken) return <AuthFrame eyebrow="CONVITE DE FUNCIONÁRIO" title="Convite recebido" subtitle="Este link é destinado a outra pessoa. Para concluir o cadastro do funcionário, encerre a sessão atual e continue com o convite."><div className="auth-form">{invitation?<div className="auth-invitation-preview"><span className="eyebrow">CLÍNICA DO CONVITE</span><strong>{invitation.clinicName}</strong><span>Função: {roleNames[invitation.role]||invitation.role}</span><small>Válido até {new Intl.DateTimeFormat('pt-BR',{dateStyle:'short',timeStyle:'short'}).format(new Date(invitation.expiresAt))}.</small></div>:!error&&<div className="auth-invitation-preview"><strong>Validando o convite…</strong><small>A clínica e a função serão identificadas pelo link.</small></div>}{error&&<ErrorText>{error}</ErrorText>}<div className="auth-note"><ShieldCheck size={15}/> Sessão atual: {user.fullName} ({user.email}). Nenhum cadastro será criado para esta conta.</div><Button type="button" onClick={()=>void logout()}>Sair e continuar com o convite <ArrowRight size={17}/></Button><div className="auth-footer"><Link to={user.role==='PATIENT'?'/portal':user.role==='SUPER_ADMIN'?'/admin':'/app'}>Voltar à conta atual</Link></div></div></AuthFrame>;
 if(user)return <Navigate to={user.role==='SUPER_ADMIN'?'/admin':user.role==='PATIENT'?'/portal':'/app'} replace/>;
 async function submit(e:FormEvent){e.preventDefault();if(busy)return;setError('');setSuccess('');if(password.length<12){setError('A senha deve ter pelo menos 12 caracteres.');return}if(accountType==='SOLO'&&(!workDays.length||workEndTime<=workStartTime)){setError('Informe os dias e um fim de agenda posterior ao início.');return}setBusy(true);try{const normalizedSpecialty=specialtyCode.trim().toUpperCase().replace(/[^A-Z0-9_-]/g,'_').slice(0,30);const result=await register({accountType,clinicName,clinicSlug,fullName,email,phone,password,invitationToken,portalLinkCode:portalLinkCode.trim(),operatingMode:accountType==='SOLO'?'SOLO':'TEAM',specialtyCode:accountType==='SOLO'?normalizedSpecialty:'',workDays:workDays.join(','),workStartTime,workEndTime,termsAccepted});if(result.pending){setSuccess(result.message);setPendingStatus(result.status);return}navigate(accountType==='PATIENT'?'/portal':'/app')}catch(err){setError(apiError(err))}finally{setBusy(false)}}
 async function resendConfirmation(){if(resending||!email.trim())return;setResending(true);setError('');try{const {data}=await api.post<{mensagem:string}>('/auth/resend-confirmation',{email:email.trim()});setResendInfo(data.mensagem)}catch(err){setError(apiError(err))}finally{setResending(false)}}
 const roleName=invitation?roleNames[invitation.role]||invitation.role:'';
 return <AuthFrame eyebrow="CRIE SEU ACESSO" title={accountType==='EMPLOYEE'?'Finalize seu cadastro':accountType==='SOLO'?'Configure seu espaço autônomo':'Vamos configurar seu perfil'} subtitle={accountType==='EMPLOYEE'?'Este convite já identifica a clínica e a função para a qual você foi convidado.':accountType==='SOLO'?'Crie seu espaço profissional sem precisar cadastrar equipe. Você será o único profissional da agenda.':'Escolha como você participa da clínica. Os campos serão ajustados ao seu tipo de cadastro.'}><form className="auth-form" onSubmit={submit}>
  {!invitationToken&&<label className="field"><span>Como deseja se cadastrar?</span><select value={accountType} onChange={e=>{setAccountType(e.target.value);setSuccess('');setError('')}}><option value="PATIENT">Sou paciente</option><option value="OWNER">Sou dono de uma clínica com equipe</option><option value="SOLO">Sou profissional autônomo, sem equipe</option></select></label>}
  {accountType==='EMPLOYEE'&&<div className="auth-invitation-preview">{invitation?<><span className="eyebrow">CONVITE DE FUNCIONÁRIO</span><strong>{invitation.clinicName}</strong><span>Função: {roleName}</span><small>Válido até {new Intl.DateTimeFormat('pt-BR',{dateStyle:'short',timeStyle:'short'}).format(new Date(invitation.expiresAt))}. Após o cadastro, a clínica revisará e ativará seu acesso.</small></>:<><strong>Validando convite...</strong><small>Não informe outra clínica. O link determina o estabelecimento e a função.</small></>}</div>}
  {accountType==='PATIENT'&&<label className="field"><span>Código individual de acesso *</span><input required minLength={20} maxLength={128} autoComplete="off" value={portalLinkCode} onChange={e=>setPortalLinkCode(e.target.value)} placeholder="Cole o código entregue pela clínica"/><small>O código é emitido pela clínica para um paciente específico, expira em 1 hora e só pode ser usado uma vez. A lista de clínicas não é pública.</small></label>}
  {(accountType==='OWNER'||accountType==='SOLO')&&<label className="field"><span>{accountType==='SOLO'?'Nome do consultório / espaço de atendimento':'Nome da clínica'}</span><input required maxLength={180} value={clinicName} onChange={e=>setClinicName(e.target.value)} placeholder={accountType==='SOLO'?'Ex.: Consultório de Fisioterapia':'Ex.: Clínica Bem Estar'}/></label>}
  {accountType==='SOLO'&&<section className="solo-registration-config"><div><strong>Seu perfil profissional</strong><small>Você será cadastrado como proprietário e também como profissional responsável pelos atendimentos.</small></div><label className="field"><span>Especialidade / área de atuação *</span><input required maxLength={30} value={specialtyCode} onChange={e=>setSpecialtyCode(e.target.value)} placeholder="Ex.: Fisioterapia, FISIO, Nutrição"/><small>Este nome aparecerá para pacientes ao solicitar um horário.</small></label><div className="solo-weekday-config"><span>Dias de atendimento *</span><div className="clt-weekdays">{[{id:'MONDAY',label:'Seg'},{id:'TUESDAY',label:'Ter'},{id:'WEDNESDAY',label:'Qua'},{id:'THURSDAY',label:'Qui'},{id:'FRIDAY',label:'Sex'},{id:'SATURDAY',label:'Sáb'},{id:'SUNDAY',label:'Dom'}].map(day=><label key={day.id}><input type="checkbox" checked={workDays.includes(day.id)} onChange={e=>setWorkDays(e.target.checked?[...workDays,day.id]:workDays.filter(d=>d!==day.id))}/>{day.label}</label>)}</div></div><div className="form-row"><label className="field"><span>Início da agenda *</span><input type="time" required value={workStartTime} onChange={e=>setWorkStartTime(e.target.value)}/></label><label className="field"><span>Fim da agenda *</span><input type="time" required value={workEndTime} onChange={e=>setWorkEndTime(e.target.value)}/></label></div><small>Você poderá ajustar sua especialidade e disponibilidade depois, na página Meu perfil.</small></section>}
  <label className="field"><span>Nome completo</span><input required maxLength={180} value={fullName} onChange={e=>setFullName(e.target.value)} placeholder="Seu nome completo"/></label>
  <div className="form-row"><label className="field"><span>E-mail</span><input required type="email" autoComplete="username" value={email} onChange={e=>setEmail(e.target.value)} placeholder="voce@email.com"/></label><label className="field"><span>Telefone</span><input value={phone} onChange={e=>setPhone(e.target.value)} placeholder="(11) 99999-9999"/></label></div>
  <label className="field"><span>Senha</span><input required type="password" autoComplete="new-password" minLength={12} value={password} onChange={e=>setPassword(e.target.value)} placeholder="Mínimo de 12 caracteres"/><small>Use uma senha forte com letras, números e símbolos.</small></label>
  {accountType==='PATIENT'&&<label className="consent-check"><input type="checkbox" required checked={termsAccepted} onChange={e=>setTermsAccepted(e.target.checked)}/><span>Li e aceito a <a href="/politica-de-privacidade.html" target="_blank" rel="noreferrer">Política de Privacidade</a> e autorizo o tratamento dos dados necessários para criar meu acesso e prestar o atendimento.</span></label>}
  {error&&<ErrorText>{error}</ErrorText>}{success&&<div className="auth-success"><ShieldCheck size={17}/><span>{success} {pendingStatus==='PENDING_EMAIL_CONFIRMATION'?<>Confira sua caixa de entrada (e o spam). Depois de confirmar, é só <Link to="/login">entrar</Link>.</>:<><Link to="/login">Ir para o login</Link> após a aprovação.</>}</span></div>}{resendInfo&&<div className="auth-success"><ShieldCheck size={17}/><span>{resendInfo}</span></div>}{success&&pendingStatus==='PENDING_EMAIL_CONFIRMATION'&&<Button type="button" variant="secondary" disabled={resending} onClick={()=>void resendConfirmation()}>{resending?'Enviando...':'Não chegou? Reenviar confirmação'}</Button>}
  <Button type="submit" disabled={busy||!!success||(accountType==='PATIENT'&&(!portalLinkCode.trim()||!termsAccepted))||(accountType==='EMPLOYEE'&&!invitation)||(accountType==='SOLO'&&workDays.length===0)}>{busy?'Enviando cadastro...':accountType==='OWNER'?'Criar minha clínica':accountType==='SOLO'?'Criar meu espaço autônomo':accountType==='PATIENT'?'Criar acesso de paciente':'Solicitar acesso à clínica' } <ArrowRight size={17}/></Button>
  {accountType!=='PATIENT'&&<p className="terms-copy">Ao continuar, você confirma que leu os termos de uso e a política de privacidade da plataforma.</p>}
 </form><div className="auth-footer">Já possui uma conta? <Link to="/login">Fazer login</Link></div></AuthFrame>
}

// O link do e-mail leva o token no fragmento, igual ao convite: não vai pra
// log de servidor nem Referer, e sai da barra de endereço ao abrir.
function tokenFromHash(): string {
  if (typeof window === 'undefined') return ''
  const token = new URLSearchParams(window.location.hash.replace(/^#/, '')).get('token') || ''
  if (window.location.hash.includes('token=')) window.history.replaceState(null, '', window.location.pathname + window.location.search)
  return token
}

export function ConfirmEmailPage() {
  // Captura uma única vez na montagem: tokenFromHash limpa o fragmento, então
  // reler a cada render devolveria vazio e a página cairia em "link sem código".
  const [token] = useState(tokenFromHash)
  const [busy,setBusy]=useState(false); const [done,setDone]=useState(false); const [error,setError]=useState('')
  async function confirm(){if(busy||!token)return;setBusy(true);setError('');try{await api.post('/auth/confirm-email',{token});setDone(true)}catch(err){setError(apiError(err))}finally{setBusy(false)}}
  return <AuthFrame eyebrow="CONFIRMAÇÃO DE E-MAIL" title="Confirme seu e-mail" subtitle="Um clique e sua conta fica pronta pra entrar.">
    <div className="auth-form">
      {done
        ? <><div className="auth-success"><ShieldCheck size={17}/><span>E-mail confirmado. Agora é só entrar com sua senha.</span></div><Link to="/login"><Button type="button">Ir para o login <ArrowRight size={17}/></Button></Link></>
        : !token
          ? <><ErrorText>Este link não tem o código de confirmação. Abra o link do e-mail ou peça um novo.</ErrorText><Link to="/reenviar-confirmacao"><Button type="button" variant="secondary">Pedir novo link</Button></Link></>
          : <>{error&&<ErrorText>{error}</ErrorText>}<Button type="button" disabled={busy} onClick={()=>void confirm()}>{busy?'Confirmando...':'Confirmar meu e-mail'} <ArrowRight size={17}/></Button>
            {error&&<div className="auth-links"><Link to="/reenviar-confirmacao">Pedir um novo link</Link><Link to="/login">Já confirmei, ir para o login</Link></div>}</>}
    </div>
  </AuthFrame>
}

export function ResendConfirmationPage() {
  const [email,setEmail]=useState(''); const [busy,setBusy]=useState(false); const [info,setInfo]=useState(''); const [error,setError]=useState('')
  async function submit(e:FormEvent){e.preventDefault();if(busy)return;setBusy(true);setError('');setInfo('');try{const {data}=await api.post<{mensagem:string}>('/auth/resend-confirmation',{email:email.trim()});setInfo(data.mensagem)}catch(err){setError(apiError(err))}finally{setBusy(false)}}
  return <AuthFrame eyebrow="CONFIRMAÇÃO DE E-MAIL" title="Reenviar confirmação" subtitle="Informe o e-mail do cadastro e enviamos um novo link.">
    <form className="auth-form" onSubmit={submit}>
      <label className="field"><span>E-mail</span><input type="email" autoComplete="username" required value={email} onChange={e=>setEmail(e.target.value)} placeholder="seuemail@clinica.com.br"/></label>
      {error&&<ErrorText>{error}</ErrorText>}{info&&<div className="auth-success"><ShieldCheck size={17}/><span>{info}</span></div>}
      <Button type="submit" disabled={busy}>{busy?'Enviando...':'Enviar novo link'} <ArrowRight size={17}/></Button>
    </form>
    <div className="auth-footer">Já confirmou? <Link to="/login">Fazer login</Link></div>
  </AuthFrame>
}

function AuthFrame({eyebrow,title,subtitle,children}:{eyebrow:string;title:string;subtitle:string;children:ReactNode}) {
  const [theme,setTheme] = useState<'light'|'dark'>(() => localStorage.getItem('cliniccare.theme') === 'dark' ? 'dark' : 'light')
  useEffect(() => {
    document.documentElement.dataset.theme = theme
    localStorage.setItem('cliniccare.theme', theme)
  }, [theme])
  const toggleTheme = () => setTheme(current => current === 'dark' ? 'light' : 'dark')
  return <div className="auth-shell">
    <div className="auth-visual"><div className="auth-visual-inner">
      <div className="brand brand-light"><div className="brand-mark"><Activity size={22}/></div><div><strong>ClinicCare</strong><small>GESTÃO CLÍNICA INTEGRADA</small></div></div>
      <div className="visual-copy"><span className="visual-kicker">CUIDADO EM CADA DETALHE</span><h2>Mais tempo para cuidar. <em>Menos tempo</em> com tarefas.</h2><p>Uma plataforma completa para organizar sua clínica, sua equipe e a jornada dos pacientes.</p><div className="visual-points"><span><Stethoscope size={17}/> Gestão clínica integrada</span><span><ShieldCheck size={17}/> Dados com isolamento por clínica</span></div></div>
      <div className="visual-foot">ClinicCare · Gestão que acompanha o cuidado</div>
    </div></div>
    <div className="auth-panel">
      <button type="button" className="auth-theme-toggle" onClick={toggleTheme} aria-label={theme === 'dark' ? 'Ativar tema claro' : 'Ativar tema escuro'} title={theme === 'dark' ? 'Tema claro' : 'Tema escuro'}>{theme === 'dark' ? <Sun size={18}/> : <Moon size={18}/>}<span>{theme === 'dark' ? 'Tema claro' : 'Tema escuro'}</span></button>
      <div className="auth-mobile-brand"><Activity size={20}/> ClinicCare</div>
      <div className="auth-content"><span className="eyebrow">{eyebrow}</span><h1>{title}</h1><p className="auth-subtitle">{subtitle}</p>{children}</div>
      <div className="auth-copyright">© {new Date().getFullYear()} ClinicCare. Todos os direitos reservados.</div>
    </div>
  </div>
}
