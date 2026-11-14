import { createContext, useContext, useEffect, useMemo, useRef, useState, ReactNode } from 'react'
import api from '../api/client'

export type User = { id: string; fullName: string; email: string; role: string; tenantId: string | null; patientId: string | null; employmentType?: string | null; specialtyCode?: string | null }
type AuthData = { accessToken: string; refreshToken: string; user: User; clinicName: string; mustChangePassword?: boolean }
type RegisterResult = { pending: boolean; message: string }
type AuthContextType = {
  user: User | null; clinicName: string; loading: boolean; mustChangePassword: boolean; clearMustChangePassword: () => void
  features: Record<string, boolean> | null; soloMode: boolean
  login: (email: string, password: string) => Promise<void>
  register: (data: Record<string, string | boolean>) => Promise<RegisterResult>
  logout: () => Promise<void>; switchPortalClinic: (tenantId: string) => Promise<void>
}
const Context = createContext<AuthContextType | null>(null)
const AUTH_KEYS = ['cliniccare.access', 'cliniccare.refresh', 'cliniccare.user', 'cliniccare.clinic', 'cliniccare.mustChangePassword']
function clearStoredAuth() { AUTH_KEYS.forEach(key => localStorage.removeItem(key)) }
function readStoredUser(): User | null {
  try {
    const raw = localStorage.getItem('cliniccare.user')
    if (!raw || !localStorage.getItem('cliniccare.access') || !localStorage.getItem('cliniccare.refresh')) return null
    return JSON.parse(raw) as User
  } catch { return null }
}
function isTransient(error: unknown): boolean {
  const status = (error as { response?: { status?: number } })?.response?.status
  return status === undefined || status >= 500
}

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<User | null>(null)
  const [clinicName, setClinicName] = useState('')
  const [loading, setLoading] = useState(true)
  const [features, setFeatures] = useState<Record<string, boolean> | null>(null)
  const [soloMode, setSoloMode] = useState(false)
  const [mustChangePassword, setMustChangePassword] = useState(() => localStorage.getItem('cliniccare.mustChangePassword') === 'true')
  // Geração da sessão: login/logout/expiração invalidam um bootstrap em andamento,
  // evitando que a checagem inicial apague uma sessão recém-criada (corrida).
  const generation = useRef(0)
  const bootstrapDone = useRef<Promise<void> | null>(null)

  useEffect(() => {
    let active = true
    const gen = generation.current
    const expired = () => {
      generation.current += 1
      clearStoredAuth()
      if (active) { setUser(null); setClinicName(''); setFeatures(null); setSoloMode(false); setMustChangePassword(false) }
    }
    window.addEventListener('cliniccare:expired', expired)

    const stored = readStoredUser()
    const run = async () => {
      if (!stored) {
        // Sem sessão completa salva, não há o que restaurar.
        if (AUTH_KEYS.some(key => localStorage.getItem(key))) clearStoredAuth()
        return
      }
      // Restaura otimisticamente; a revalidação abaixo corrige ou expira.
      if (active && generation.current === gen) {
        setUser(stored)
        setClinicName(localStorage.getItem('cliniccare.clinic') || 'ClinicCare')
      }
      try {
        const { data } = await api.get<{ instanceId: string }>('/auth/instance')
        if (data?.instanceId) localStorage.setItem('cliniccare.instance', data.instanceId)
        // Revalida papel/status/clínica no servidor (não confia só no salvo).
        const me = await api.get<{ userId: string; tenantId: string | null; email: string; role: string; fullName: string; patientId: string | null }>('/auth/me')
        if (!active || generation.current !== gen) return
        const refreshed: User = {
          ...stored,
          id: me.data.userId || stored.id,
          tenantId: me.data.tenantId ?? stored.tenantId,
          email: me.data.email || stored.email,
          role: me.data.role || stored.role,
          fullName: me.data.fullName || stored.fullName,
          patientId: me.data.patientId ?? stored.patientId,
        }
        localStorage.setItem('cliniccare.user', JSON.stringify(refreshed))
        setUser(refreshed)
      } catch (error) {
        if (!active || generation.current !== gen) return
        if (isTransient(error)) {
          // Falha transitória (API fora/5xx): NÃO apagar tokens nem derrubar
          // a sessão — o usuário continua e pode tentar novamente.
          return
        }
        // 401/403: sessão realmente inválida.
        clearStoredAuth(); setUser(null); setClinicName('')
      }
    }
    bootstrapDone.current = run().finally(() => { if (active) setLoading(false) })
    return () => { active = false; window.removeEventListener('cliniccare:expired', expired) }
  }, [])

  // Features do plano + modo solo, para guardas de rota/menu coerentes.
  useEffect(() => {
    if (!user || user.role === 'PATIENT' || user.role === 'SUPER_ADMIN') { setFeatures(null); setSoloMode(false); return }
    let active = true
    api.get<{ features: Record<string, boolean> }>('/platform/features')
      .then(r => { if (active) setFeatures(r.data.features || {}) })
      .catch(() => { if (active) setFeatures(null) })
    if (user.tenantId) {
      api.get<{ soloMode?: boolean }>('/clinic')
        .then(r => { if (active) setSoloMode(r.data.soloMode === true) })
        .catch(() => { if (active) setSoloMode(false) })
    } else setSoloMode(false)
    return () => { active = false }
  }, [user?.id, user?.tenantId, user?.role])

  const apply = (data: AuthData) => {
    generation.current += 1
    localStorage.setItem('cliniccare.access', data.accessToken)
    localStorage.setItem('cliniccare.refresh', data.refreshToken)
    localStorage.setItem('cliniccare.user', JSON.stringify(data.user))
    localStorage.setItem('cliniccare.clinic', data.clinicName || 'ClinicCare')
    if (data.mustChangePassword) localStorage.setItem('cliniccare.mustChangePassword', 'true'); else localStorage.removeItem('cliniccare.mustChangePassword')
    setMustChangePassword(data.mustChangePassword === true)
    setUser(data.user)
    setClinicName(data.clinicName || 'ClinicCare')
    setLoading(false)
  }
  const login = async (email: string, password: string) => {
    // Espera o bootstrap terminar para não competir com a restauração.
    if (bootstrapDone.current) { try { await bootstrapDone.current } catch { /* segue */ } }
    const { data } = await api.post<AuthData>('/auth/login', { email, password })
    apply(data)
  }
  const register = async (payload: Record<string, string | boolean>): Promise<RegisterResult> => {
    const { data } = await api.post<{ status: string; message: string; auth: AuthData | null }>('/auth/register', payload)
    if (data.auth) apply(data.auth)
    return { pending: data.status === 'PENDING_APPROVAL', message: data.message }
  }
  const switchPortalClinic = async (tenantId: string) => {
    const { data } = await api.post<AuthData>(`/portal/clinics/${encodeURIComponent(tenantId)}/switch`)
    apply(data)
  }
  const logout = async () => {
    generation.current += 1
    const refreshToken = localStorage.getItem('cliniccare.refresh')
    try { await api.post('/auth/logout', { refreshToken }) } catch { /* encerra localmente mesmo offline */ }
    clearStoredAuth()
    setUser(null); setClinicName(''); setFeatures(null); setSoloMode(false); setMustChangePassword(false)
  }
  const clearMustChangePassword = () => { localStorage.removeItem('cliniccare.mustChangePassword'); setMustChangePassword(false) }
  const value = useMemo(
    () => ({ user, clinicName, loading, features, soloMode, mustChangePassword, clearMustChangePassword, login, register, logout, switchPortalClinic }),
    [user, clinicName, loading, features, soloMode, mustChangePassword],
  )
  return <Context.Provider value={value}>{children}</Context.Provider>
}
export function useAuth() { const ctx = useContext(Context); if (!ctx) throw new Error('useAuth deve ser usado dentro de AuthProvider'); return ctx }
