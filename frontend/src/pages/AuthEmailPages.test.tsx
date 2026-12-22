import { fireEvent, render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import api from '../api/client'
import { useAuth } from '../auth/AuthContext'
import { ConfirmEmailPage, LoginPage, RegisterPage, ResendConfirmationPage } from './AuthPages'

vi.mock('../api/client', () => ({
  default: { get: vi.fn(), post: vi.fn() },
  apiError: (err: unknown) => (err as { response?: { data?: { erro?: string } } })?.response?.data?.erro || 'Erro inesperado',
}))
vi.mock('../auth/AuthContext', () => ({ useAuth: vi.fn() }))

const postMock = vi.mocked(api.post)
const getMock = vi.mocked(api.get)
const useAuthMock = vi.mocked(useAuth)

function mount(page: React.ReactNode) {
  return render(<MemoryRouter>{page}</MemoryRouter>)
}

beforeEach(() => {
  vi.clearAllMocks()
  window.history.replaceState(null, '', '/')
  useAuthMock.mockReturnValue({
    user: null, login: vi.fn(), register: vi.fn(), logout: vi.fn(),
  } as never)
})

describe('confirmação de e-mail', () => {
  it('confirma pelo token do fragmento e libera o login', async () => {
    window.history.replaceState(null, '', '/confirmar-email#token=abc123')
    postMock.mockResolvedValue({ data: { mensagem: 'ok' } } as never)
    mount(<ConfirmEmailPage />)
    fireEvent.click(screen.getByRole('button', { name: /Confirmar meu e-mail/ }))
    await waitFor(() => expect(screen.getByText(/E-mail confirmado/)).toBeInTheDocument())
    expect(postMock).toHaveBeenCalledWith('/auth/confirm-email', { token: 'abc123' })
    expect(window.location.hash).toBe('')
  })

  it('sem token, orienta pedir um novo link', () => {
    mount(<ConfirmEmailPage />)
    expect(screen.getByText(/não tem o código de confirmação/)).toBeInTheDocument()
    expect(screen.getByRole('button', { name: /Pedir novo link/ })).toBeInTheDocument()
  })

  it('link expirado mostra erro e caminho pra pedir outro', async () => {
    window.history.replaceState(null, '', '/confirmar-email#token=velho')
    postMock.mockRejectedValue({ response: { status: 400, data: { erro: 'Link de confirmação inválido ou expirado. Peça um novo link e tente de novo.' } } })
    mount(<ConfirmEmailPage />)
    fireEvent.click(screen.getByRole('button', { name: /Confirmar meu e-mail/ }))
    await waitFor(() => expect(screen.getByText(/inválido ou expirado/)).toBeInTheDocument())
    expect(screen.getByRole('link', { name: /Pedir um novo link/ })).toBeInTheDocument()
  })

  it('reenvio responde com mensagem genérica', async () => {
    postMock.mockResolvedValue({ data: { mensagem: 'Se houver uma conta aguardando confirmação para esse e-mail, enviamos um novo link.' } } as never)
    const { container } = mount(<ResendConfirmationPage />)
    fireEvent.change(container.querySelector('input[type="email"]')!, { target: { value: 'maria@clinica.test' } })
    fireEvent.submit(container.querySelector('form')!)
    await waitFor(() => expect(screen.getByText(/Se houver uma conta aguardando/)).toBeInTheDocument())
    expect(postMock).toHaveBeenCalledWith('/auth/resend-confirmation', { email: 'maria@clinica.test' })
  })
})

describe('login sem confirmar o e-mail', () => {
  it('mostra o motivo e oferece reenviar a confirmação', async () => {
    const login = vi.fn().mockRejectedValue({
      response: { status: 403, data: { erro: 'Confirme seu e-mail para entrar.' } },
    })
    useAuthMock.mockReturnValue({ user: null, login, register: vi.fn(), logout: vi.fn() } as never)
    postMock.mockResolvedValue({ data: { mensagem: 'Se houver uma conta aguardando confirmação para esse e-mail, enviamos um novo link.' } } as never)
    const { container } = mount(<LoginPage />)
    fireEvent.change(container.querySelector('input[type="email"]')!, { target: { value: 'maria@clinica.test' } })
    fireEvent.change(container.querySelector('input[type="password"]')!, { target: { value: 'SenhaForte#2026' } })
    fireEvent.submit(container.querySelector('form')!)
    await waitFor(() => expect(screen.getByText(/Confirme seu e-mail para entrar/)).toBeInTheDocument())

    fireEvent.click(screen.getByRole('button', { name: /Reenviar e-mail de confirmação/ }))
    await waitFor(() => expect(screen.getByText(/Se houver uma conta aguardando/)).toBeInTheDocument())
    expect(postMock).toHaveBeenCalledWith('/auth/resend-confirmation', { email: 'maria@clinica.test' })
  })
})

describe('convite de funcionário', () => {
  it('mantém o token do fragmento após limpar o hash e re-renderizar com sessão ativa', async () => {
    window.history.replaceState(null, '', '/cadastro#convite=token-convite')
    useAuthMock.mockReturnValue({
      user: { fullName: 'Proprietária Demo', email: 'proprietaria@cliniccare.demo', role: 'CLINIC_OWNER' },
      login: vi.fn(), register: vi.fn(), logout: vi.fn(),
    } as never)
    getMock.mockResolvedValue({ data: { clinicName: 'Clínica Modelo ClinicCare', role: 'THERAPIST', expiresAt: '2026-12-20T12:00:00Z' } } as never)
    const { rerender } = mount(<RegisterPage />)
    // O hash sai da barra de endereço, mas o token capturado não pode sumir
    // no re-render (a sessão é restaurada depois do primeiro render).
    expect(window.location.hash).toBe('')
    rerender(<MemoryRouter><RegisterPage /></MemoryRouter>)
    expect(screen.getByRole('heading', { name: 'Convite recebido' })).toBeInTheDocument()
    await waitFor(() => expect(screen.getByText('Clínica Modelo ClinicCare')).toBeInTheDocument())
    expect(getMock).toHaveBeenCalledWith('/auth/invitations/token-convite')
  })
})
