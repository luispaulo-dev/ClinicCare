import { CalendarDays, ChartNoAxesCombined, ClipboardList, CreditCard, LayoutDashboard, Settings, Users, UserRound, Layers, WalletCards, CircleDollarSign } from 'lucide-react'
import type { LucideIcon } from 'lucide-react'

export type NavItem = { to: string; label: string; icon: LucideIcon; roles: string[]; end?: boolean; feature?: string }
export type NavigationUser = { role: string; employmentType?: string | null } | null
export type NavigationFeatures = Record<string, boolean> | null

const OWNER = 'CLINIC_OWNER'; const ADMIN = 'CLINIC_ADMIN'; const COORDINATOR = 'COORDINATOR'
const THERAPIST = 'THERAPIST'; const RECEPTIONIST = 'RECEPTIONIST'; const STAFF = 'STAFF'

/** Matriz única menu+rotas (menor privilégio): prontuários owner+terapeuta;
 * financeiro owner+admin; relatórios owner+admin+coordenação (folha só owner, na página);
 * equipe owner+admin+coordenação; plano/configurações owner+admin. */
export type RouteAccess = { path: string; roles: string[]; feature?: string; hideInSoloMode?: boolean; employmentType?: string }
export const ROUTE_ACCESS: RouteAccess[] = [
  { path: '/app/minha-producao', roles: [THERAPIST], employmentType: 'SERVICE_PROVIDER' },
  { path: '/app/pacientes', roles: [OWNER, ADMIN, COORDINATOR, THERAPIST, RECEPTIONIST] },
  { path: '/app/equipe', roles: [OWNER, ADMIN, COORDINATOR], hideInSoloMode: true },
  { path: '/app/agenda', roles: [OWNER, ADMIN, COORDINATOR, THERAPIST, RECEPTIONIST, STAFF] },
  { path: '/app/prontuarios', roles: [OWNER, THERAPIST], feature: 'prontuario' },
  { path: '/app/financeiro', roles: [OWNER, ADMIN], feature: 'financeiro' },
  { path: '/app/relatorios', roles: [OWNER, ADMIN, COORDINATOR], feature: 'relatorios' },
  { path: '/app/cadastros', roles: [OWNER, ADMIN, COORDINATOR] },
  { path: '/app/plano', roles: [OWNER, ADMIN] },
  { path: '/app/configuracoes', roles: [OWNER, ADMIN] },
  { path: '/app/notificacoes', roles: [OWNER, ADMIN, COORDINATOR, THERAPIST, RECEPTIONIST, STAFF] },
  { path: '/app/perfil', roles: [OWNER, ADMIN, COORDINATOR, THERAPIST, RECEPTIONIST, STAFF] },
  { path: '/app', roles: [OWNER, ADMIN, COORDINATOR, THERAPIST, RECEPTIONIST, STAFF] },
]
export function findRouteAccess(pathname: string): RouteAccess | undefined {
  return [...ROUTE_ACCESS].sort((a, b) => b.path.length - a.path.length)
    .find(item => pathname === item.path || pathname.startsWith(`${item.path}/`))
}
export function canAccessRoute(user: NavigationUser, pathname: string, features: NavigationFeatures, soloMode: boolean): boolean {
  if (!user) return false
  const access = findRouteAccess(pathname)
  if (!access || !access.roles.includes(user.role)) return false
  if (access.hideInSoloMode && soloMode) return false
  if (access.employmentType && user.employmentType !== access.employmentType) return false
  // features=null: ainda não carregado/falha transitória — não bloquear; backend é a autoridade.
  if (access.feature && features !== null && features[access.feature] !== true) return false
  return true
}
const links: NavItem[] = [
  { to: '/app', label: 'Visão geral', icon: LayoutDashboard, end: true, roles: [OWNER, ADMIN, COORDINATOR, THERAPIST, RECEPTIONIST] },
  { to: '/app/pacientes', label: 'Pacientes', icon: Users, roles: [OWNER, ADMIN, COORDINATOR, THERAPIST, RECEPTIONIST] },
  { to: '/app/equipe', label: 'Equipe', icon: UserRound, roles: [OWNER, ADMIN, COORDINATOR] },
  { to: '/app/agenda', label: 'Agenda', icon: CalendarDays, roles: [OWNER, ADMIN, COORDINATOR, THERAPIST, RECEPTIONIST, STAFF] },
  { to: '/app/minha-producao', label: 'Minha produção', icon: CircleDollarSign, roles: [THERAPIST] },
  { to: '/app/prontuarios', label: 'Prontuários', icon: ClipboardList, roles: [OWNER, THERAPIST], feature: 'prontuario' },
  { to: '/app/financeiro', label: 'Financeiro', icon: WalletCards, roles: [OWNER, ADMIN], feature: 'financeiro' },
  { to: '/app/relatorios', label: 'Relatórios', icon: ChartNoAxesCombined, roles: [OWNER, ADMIN, COORDINATOR], feature: 'relatorios' },
]
const management: NavItem[] = [
  { to: '/app/cadastros', label: 'Cadastros e setores', icon: Layers, roles: [OWNER, ADMIN, COORDINATOR] },
  { to: '/app/plano', label: 'Plano e assinatura', icon: CreditCard, roles: [OWNER, ADMIN] },
  { to: '/app/configuracoes', label: 'Configurações', icon: Settings, roles: [OWNER, ADMIN] },
]
export function getVisibleNavigation(user: NavigationUser, features: NavigationFeatures, soloMode: boolean): { links: NavItem[]; management: NavItem[] } {
  if (!user) return { links: [], management: [] }
  return {
    links: links.filter(item => item.roles.includes(user.role) && canAccessRoute(user, item.to, features, soloMode)),
    management: management.filter(item => item.roles.includes(user.role) && canAccessRoute(user, item.to, features, soloMode)),
  }
}
export function homePathForRole(role?: string | null): string {
  if (role === 'PATIENT') return '/portal'
  if (role === 'SUPER_ADMIN') return '/admin'
  if (role === 'STAFF' || role === 'THERAPIST') return '/app/agenda'
  return '/app'
}
