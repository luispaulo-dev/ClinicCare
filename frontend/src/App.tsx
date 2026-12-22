import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom'
import { AuthProvider, useAuth } from './auth/AuthContext'
import { homePathForRole } from './auth/roleAccess'
import SuperAdminPage from './pages/SuperAdminPage'
import StaffSchedulePage from './pages/StaffSchedulePage'
import MyPayrollPage from './pages/MyPayrollPage'
import ProtectedRoute from './components/ProtectedRoute'
import ErrorBoundary from './components/ErrorBoundary'
import AppLayout, { PortalLayout } from './layouts/AppLayout'
import { ConfirmEmailPage, LoginPage, RegisterPage, ResendConfirmationPage } from './pages/AuthPages'
import { DashboardPage, PatientsPage, TeamPage, AgendaPage, RecordsPage, FinancePage, CatalogPage, SettingsPage, PlansPage, NotificationsPage, ReportsPage, PortalPage, ProfilePage } from './pages/Pages'
import { AppointmentDetailPage, PatientDetailPage, TeamDetailPage, ClinicalRecordDetailPage, FinanceEntryDetailPage, FinanceMetricDetailPage, ReportDetailPage } from './pages/DetailPages'
import './styles.css'

function HomePage() {
  const { user } = useAuth()
  return ['STAFF', 'THERAPIST'].includes(user?.role || '') ? <Navigate to="/app/agenda" replace /> : <DashboardPage />
}
function AgendaRoute() {
  const { user } = useAuth()
  return user?.role === 'STAFF' ? <StaffSchedulePage /> : <AgendaPage />
}
function UnknownRoute() {
  const { user, loading } = useAuth()
  if (loading) return <div className="auth-loading" role="status">Verificando sessão...</div>
  return <Navigate to={user ? homePathForRole(user.role) : '/login'} replace />
}
const guard = (accessPath: string) => <ProtectedRoute accessPath={accessPath} />

function RoutesView() {
  return <Routes>
    <Route path="/" element={<Navigate to="/login" replace />} />
    <Route path="/login" element={<LoginPage />} />
    <Route path="/cadastro" element={<RegisterPage />} />
    <Route path="/confirmar-email" element={<ConfirmEmailPage />} />
    <Route path="/reenviar-confirmacao" element={<ResendConfirmationPage />} />
    <Route element={<ProtectedRoute />}>
      <Route path="/app" element={<AppLayout />}>
        <Route index element={<HomePage />} />
        <Route element={guard('/app/pacientes')}>
          <Route path="pacientes" element={<PatientsPage />} />
          <Route path="pacientes/:patientId" element={<PatientDetailPage />} />
        </Route>
        <Route element={guard('/app/equipe')}>
          <Route path="equipe" element={<TeamPage />} />
          <Route path="equipe/:memberId" element={<TeamDetailPage />} />
        </Route>
        <Route element={guard('/app/agenda')}>
          <Route path="agenda" element={<AgendaRoute />} />
          <Route path="agenda/:appointmentId" element={<AppointmentDetailPage />} />
        </Route>
        <Route element={guard('/app/minha-producao')}>
          <Route path="minha-producao" element={<MyPayrollPage />} />
        </Route>
        <Route element={guard('/app/prontuarios')}>
          <Route path="prontuarios" element={<RecordsPage />} />
          <Route path="prontuarios/:recordId" element={<ClinicalRecordDetailPage />} />
        </Route>
        <Route element={guard('/app/financeiro')}>
          <Route path="financeiro" element={<FinancePage />} />
          <Route path="financeiro/detalhes/:kind" element={<FinanceMetricDetailPage />} />
          <Route path="financeiro/lancamentos/:entryId" element={<FinanceEntryDetailPage />} />
        </Route>
        <Route element={guard('/app/cadastros')}><Route path="cadastros" element={<CatalogPage />} /></Route>
        <Route element={guard('/app/configuracoes')}><Route path="configuracoes" element={<SettingsPage />} /></Route>
        <Route element={guard('/app/perfil')}><Route path="perfil" element={<ProfilePage />} /></Route>
        <Route element={guard('/app/plano')}><Route path="plano" element={<PlansPage />} /></Route>
        <Route element={guard('/app/notificacoes')}><Route path="notificacoes" element={<NotificationsPage />} /></Route>
        <Route element={guard('/app/relatorios')}>
          <Route path="relatorios" element={<ReportsPage />} />
          <Route path="relatorios/detalhe/:section" element={<ReportDetailPage />} />
        </Route>
        <Route path="*" element={<Navigate to="/app" replace />} />
      </Route>
    </Route>
    <Route element={<ProtectedRoute allowSuperAdmin />}><Route path="/admin" element={<SuperAdminPage />} /></Route>
    <Route element={<ProtectedRoute allowPatient />}>
      <Route path="/portal" element={<PortalLayout />}>
        <Route index element={<PortalPage />} />
        <Route path="*" element={<Navigate to="/portal" replace />} />
      </Route>
    </Route>
    <Route path="*" element={<UnknownRoute />} />
  </Routes>
}
export default function App() {
  return <BrowserRouter><AuthProvider><ErrorBoundary><RoutesView /></ErrorBoundary></AuthProvider></BrowserRouter>
}
