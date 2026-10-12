import axios, { AxiosError, InternalAxiosRequestConfig } from 'axios'

// NOTA MVP: tokens em localStorage por ora; migrar refresh para cookie
// HttpOnly/Secure/SameSite exige mudança no backend (documentado no README).
const api = axios.create({ baseURL: '/api', timeout: 20000 })
let refreshing: Promise<string | null> | null = null

api.interceptors.request.use((config: InternalAxiosRequestConfig) => {
  const token = localStorage.getItem('cliniccare.access')
  if (token) config.headers.Authorization = `Bearer ${token}`
  return config
})

api.interceptors.response.use(response => response, async (error: AxiosError) => {
  const original = error.config as (InternalAxiosRequestConfig & { _retry?: boolean }) | undefined
  if (error.response?.status === 401 && original && !original._retry && !original.url?.includes('/auth/')) {
    const refreshToken = localStorage.getItem('cliniccare.refresh')
    if (!refreshToken) {
      // Sem refresh não há como recuperar: expira a sessão em vez de deixar
      // a interface "logada" com todas as chamadas falhando.
      localStorage.removeItem('cliniccare.access'); localStorage.removeItem('cliniccare.refresh')
      window.dispatchEvent(new Event('cliniccare:expired'))
      return Promise.reject(error)
    }
    original._retry = true
    if (!refreshing) {
      refreshing = axios.post('/api/auth/refresh', { refreshToken }).then(res => {
        localStorage.setItem('cliniccare.access', res.data.accessToken)
        localStorage.setItem('cliniccare.refresh', res.data.refreshToken)
        return res.data.accessToken as string
      }).catch(() => {
        localStorage.removeItem('cliniccare.access'); localStorage.removeItem('cliniccare.refresh'); window.dispatchEvent(new Event('cliniccare:expired'))
        return null
      }).finally(() => { refreshing = null })
    }
    const token = await refreshing
    if (token) { original.headers.Authorization = `Bearer ${token}`; return api(original) }
  }
  return Promise.reject(error)
})

export function apiError(error: unknown): string {
  if (axios.isAxiosError(error)) {
    const data = error.response?.data
    const body = data && typeof data === 'object' ? data as { erro?: string; message?: string; detail?: string } : undefined
    if (body?.erro) return body.erro
    if (body?.detail) return body.detail
    if (body?.message) return body.message
    if (typeof data === 'string' && data.trim() && !data.trimStart().startsWith('<')) return data.trim().slice(0, 500)
    return error.response
      ? `A solicitação falhou (HTTP ${error.response.status}). Consulte a mensagem da API nos logs caso o erro persista.`
      : 'Não foi possível conectar à API. Verifique se o serviço está iniciado.'
  }
  return error instanceof Error ? error.message : 'Ocorreu um erro inesperado.'
}
export default api
