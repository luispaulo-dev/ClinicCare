import { act, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import api from '../api/client'
import { AuthProvider, useAuth, type User } from './AuthContext'

vi.mock('../api/client', () => ({ default: { get: vi.fn(), post: vi.fn() } }))

const getMock = vi.mocked(api.get)
const postMock = vi.mocked(api.post)
const user: User = {
  id: 'user-1', fullName: 'Maria Teste', email: 'maria@example.test', role: 'CLINIC_OWNER',
  tenantId: 'tenant-1', patientId: null,
}
const authData = {
  accessToken: 'access-new', refreshToken: 'refresh-new', user, clinicName: 'Clínica Teste',
}

function Probe() {
  const auth = useAuth()
  return <section>
    <div data-testid="loading">{String(auth.loading)}</div>
    <div data-testid="user">{auth.user?.email ?? 'sem usuário'}</div>
    <div data-testid="clinic">{auth.clinicName}</div>
    <button onClick={() => void auth.login('maria@example.test', 'senha')}>login</button>
    <button onClick={() => void auth.register({ fullName: 'Maria' }).then(result => {
      document.querySelector('[data-testid="result"]')!.textContent = `${result.pending}|${result.message}`
    })}>register</button>
    <button onClick={() => void auth.logout()}>logout</button>
    <button onClick={() => void auth.switchPortalClinic('tenant / 2')}>switch</button>
    <output data-testid="result" />
  </section>
}

function mount() {
  return render(<AuthProvider><Probe /></AuthProvider>)
}

function seedSession() {
  localStorage.setItem('cliniccare.instance', 'instance-1')
  localStorage.setItem('cliniccare.access', 'access-old')
  localStorage.setItem('cliniccare.refresh', 'refresh-old')
  localStorage.setItem('cliniccare.user', JSON.stringify(user))
  localStorage.setItem('cliniccare.clinic', 'Clínica Antiga')
}

beforeEach(() => {
  vi.clearAllMocks()
  getMock.mockImplementation((url: string) => {
    if (url === '/auth/instance') return Promise.resolve({ data: { instanceId: 'instance-1' } } as never)
    if (url === '/auth/me') return Promise.resolve({ data: { userId: user.id, tenantId: user.tenantId, email: user.email, role: user.role, fullName: user.fullName, patientId: null } } as never)
    if (url === '/platform/features') return Promise.resolve({ data: { features: {} } } as never)
    if (url === '/clinic') return Promise.resolve({ data: { soloMode: false } } as never)
    return Promise.reject(new Error(`GET inesperado ${url}`))
  })
})

describe('AuthProvider — ciclo de sessão', () => {
  it('restaura sessão somente quando a instância da API é a mesma', async () => {
    seedSession()
    mount()
    await waitFor(() => expect(screen.getByTestId('loading')).toHaveTextContent('false'))
    expect(screen.getByTestId('user')).toHaveTextContent(user.email)
    expect(screen.getByTestId('clinic')).toHaveTextContent('Clínica Antiga')
  })

  it('mantém sessão revalidada após reinicialização da API', async () => {
    seedSession()
    getMock.mockImplementation((url: string) => {
      if (url === '/auth/instance') return Promise.resolve({ data: { instanceId: 'instance-2' } } as never)
      if (url === '/auth/me') return Promise.resolve({ data: { userId: user.id, tenantId: user.tenantId, email: user.email, role: user.role, fullName: user.fullName, patientId: null } } as never)
      if (url === '/platform/features') return Promise.resolve({ data: { features: {} } } as never)
      if (url === '/clinic') return Promise.resolve({ data: { soloMode: false } } as never)
      return Promise.reject(new Error(`GET inesperado ${url}`))
    })
    mount()
    await waitFor(() => expect(screen.getByTestId('loading')).toHaveTextContent('false'))
    expect(screen.getByTestId('user')).toHaveTextContent(user.email)
    expect(localStorage.getItem('cliniccare.access')).toBe('access-old')
    expect(localStorage.getItem('cliniccare.instance')).toBe('instance-2')
  })

  it('não apaga tokens em falha transitória de bootstrap', async () => {
    seedSession()
    getMock.mockRejectedValue(new Error('API indisponível'))
    mount()
    await waitFor(() => expect(screen.getByTestId('loading')).toHaveTextContent('false'))
    expect(screen.getByTestId('user')).toHaveTextContent(user.email)
    expect(localStorage.getItem('cliniccare.access')).toBe('access-old')
    expect(localStorage.getItem('cliniccare.refresh')).toBe('refresh-old')
  })

  it('não tenta restaurar sessão incompleta', async () => {
    localStorage.setItem('cliniccare.instance', 'instance-1')
    localStorage.setItem('cliniccare.access', 'access-without-refresh')
    mount()
    await waitFor(() => expect(screen.getByTestId('loading')).toHaveTextContent('false'))
    expect(screen.getByTestId('user')).toHaveTextContent('sem usuário')
    expect(localStorage.getItem('cliniccare.access')).toBeNull()
  })

  it('rejeita uso do hook fora do provider', () => {
    function InvalidProbe() { useAuth(); return null }
    expect(() => render(<InvalidProbe />)).toThrow('useAuth deve ser usado dentro de AuthProvider')
  })

  it('faz login e persiste tokens, usuário e clínica', async () => {
    postMock.mockResolvedValue({ data: authData } as never)
    mount()
    await waitFor(() => expect(screen.getByTestId('loading')).toHaveTextContent('false'))
    fireEvent.click(screen.getByRole('button', { name: 'login' }))
    await waitFor(() => expect(screen.getByTestId('user')).toHaveTextContent(user.email))
    expect(postMock).toHaveBeenCalledWith('/auth/login', { email: 'maria@example.test', password: 'senha' })
    expect(localStorage.getItem('cliniccare.access')).toBe('access-new')
    expect(localStorage.getItem('cliniccare.refresh')).toBe('refresh-new')
    expect(JSON.parse(localStorage.getItem('cliniccare.user')!)).toEqual(user)
    expect(screen.getByTestId('clinic')).toHaveTextContent('Clínica Teste')
  })

  it('registra funcionário pendente sem criar sessão', async () => {
    postMock.mockResolvedValue({ data: { status: 'PENDING_APPROVAL', message: 'Aguardando aprovação', auth: null } } as never)
    mount()
    await waitFor(() => expect(screen.getByTestId('loading')).toHaveTextContent('false'))
    fireEvent.click(screen.getByRole('button', { name: 'register' }))
    await waitFor(() => expect(screen.getByTestId('result')).toHaveTextContent('true|Aguardando aprovação'))
    expect(screen.getByTestId('user')).toHaveTextContent('sem usuário')
    expect(localStorage.getItem('cliniccare.access')).toBeNull()
  })

  it('registra e autentica quando a API retorna uma sessão ativa', async () => {
    postMock.mockResolvedValue({ data: { status: 'ACTIVE', message: 'Conta criada', auth: authData } } as never)
    mount()
    await waitFor(() => expect(screen.getByTestId('loading')).toHaveTextContent('false'))
    fireEvent.click(screen.getByRole('button', { name: 'register' }))
    await waitFor(() => expect(screen.getByTestId('user')).toHaveTextContent(user.email))
    expect(localStorage.getItem('cliniccare.access')).toBe('access-new')
  })

  it('encerra sessão local mesmo quando a API de logout falha', async () => {
    seedSession()
    postMock.mockRejectedValue(new Error('offline'))
    mount()
    await waitFor(() => expect(screen.getByTestId('user')).toHaveTextContent(user.email))
    fireEvent.click(screen.getByRole('button', { name: 'logout' }))
    await waitFor(() => expect(screen.getByTestId('user')).toHaveTextContent('sem usuário'))
    expect(localStorage.getItem('cliniccare.access')).toBeNull()
    expect(localStorage.getItem('cliniccare.user')).toBeNull()
  })

  it('limpa a sessão ao receber evento de expiração do token', async () => {
    seedSession()
    mount()
    await waitFor(() => expect(screen.getByTestId('user')).toHaveTextContent(user.email))
    act(() => window.dispatchEvent(new Event('cliniccare:expired')))
    expect(screen.getByTestId('user')).toHaveTextContent('sem usuário')
    expect(localStorage.getItem('cliniccare.refresh')).toBeNull()
  })

  it('troca o contexto da clínica do portal com tenant codificado na URL', async () => {
    seedSession()
    postMock.mockResolvedValue({ data: { ...authData, clinicName: 'Clínica Nova' } } as never)
    mount()
    await waitFor(() => expect(screen.getByTestId('user')).toHaveTextContent(user.email))
    fireEvent.click(screen.getByRole('button', { name: 'switch' }))
    await waitFor(() => expect(screen.getByTestId('clinic')).toHaveTextContent('Clínica Nova'))
    expect(postMock).toHaveBeenCalledWith('/portal/clinics/tenant%20%2F%202/switch')
  })
})
