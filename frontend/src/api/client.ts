import axios, { AxiosError, InternalAxiosRequestConfig } from 'axios'

// Auditoria H12: access token só em memória; refresh token só em cookie
// HttpOnly/SameSite=Strict emitido pelo backend. Nada de token em localStorage.
const api = axios.create({ baseURL: '/api', timeout: 20000, withCredentials: true })
let accessToken: string | null = null
let refreshing: Promise<unknown> | null = null

export function setAccessToken(token: string | null) { accessToken = token }

// Refresh single-flight compartilhado entre o bootstrap do AuthContext e o
// interceptor de 401. Sem isso, os dois disparam POST /auth/refresh ao mesmo
// tempo com o mesmo cookie: o backend rotaciona no primeiro e trata o
// segundo como REUSO de token, revogando a família inteira e derrubando a
// sessão recém-restaurada (user vira null e a tela desmonta no meio do uso).
export function refreshSession<T>(): Promise<T> {
  if (!refreshing) {
    refreshing = axios.post('/api/auth/refresh', {}, { withCredentials: true, headers: { 'X-ClinicCare-Client': '1' } })
      .then(res => { accessToken = res.data.accessToken as string; return res.data as T })
      .finally(() => { refreshing = null })
  }
  return refreshing as Promise<T>
}

api.interceptors.request.use((config: InternalAxiosRequestConfig) => {
  config.headers['X-ClinicCare-Client'] = '1'
  if (accessToken) config.headers.Authorization = `Bearer ${accessToken}`
  return config
})

api.interceptors.response.use(response => response, async (error: AxiosError) => {
  const original = error.config as (InternalAxiosRequestConfig & { _retry?: boolean }) | undefined
  if (error.response?.status === 401 && original && !original._retry && !original.url?.includes('/auth/')) {
    original._retry = true
    try {
      const data = await refreshSession<{ accessToken: string }>()
      original.headers.Authorization = `Bearer ${data.accessToken}`
      return api(original)
    } catch {
      accessToken = null
      window.dispatchEvent(new Event('cliniccare:expired'))
    }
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
