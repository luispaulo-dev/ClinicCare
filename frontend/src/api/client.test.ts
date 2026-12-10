import { describe, expect, it } from 'vitest'
import { apiError } from './client'

function axiosLikeError(status?: number, data?: unknown): unknown {
  const error = new Error('request failed') as Error & {
    isAxiosError: boolean
    response?: { status: number; data: unknown }
  }
  error.isAxiosError = true
  if (status !== undefined) error.response = { status, data }
  return error
}

describe('apiError — mensagens compreensíveis da API', () => {
  it('prioriza o campo erro retornado pelo backend', () => {
    expect(apiError(axiosLikeError(400, { erro: 'E-mail inválido', message: 'Outra mensagem' })))
      .toBe('E-mail inválido')
  })

  it('usa detail quando erro não existe', () => {
    expect(apiError(axiosLikeError(422, { detail: 'Dados inconsistentes' }))).toBe('Dados inconsistentes')
  })

  it('usa message quando erro e detail não existem', () => {
    expect(apiError(axiosLikeError(409, { message: 'Registro duplicado' }))).toBe('Registro duplicado')
  })

  it('exibe texto simples devolvido pelo servidor, limitado a 500 caracteres', () => {
    const raw = `  ${'x'.repeat(600)}  `
    expect(apiError(axiosLikeError(400, raw))).toBe('x'.repeat(500))
  })

  it('não expõe páginas HTML como mensagem de erro', () => {
    expect(apiError(axiosLikeError(502, '<html>proxy error</html>')))
      .toContain('HTTP 502')
  })

  it('informa o status HTTP quando o corpo não contém mensagem útil', () => {
    expect(apiError(axiosLikeError(403, {}))).toContain('HTTP 403')
  })

  it('distingue falha de conexão sem resposta HTTP', () => {
    expect(apiError(axiosLikeError())).toContain('Verifique se o serviço está iniciado')
  })

  it('preserva mensagens de erros comuns', () => {
    expect(apiError(new Error('Falha ao validar formulário'))).toBe('Falha ao validar formulário')
  })

  it('trata valores não Error de forma segura', () => {
    expect(apiError(null)).toBe('Ocorreu um erro inesperado.')
    expect(apiError({ reason: 'unknown' })).toBe('Ocorreu um erro inesperado.')
  })
})
