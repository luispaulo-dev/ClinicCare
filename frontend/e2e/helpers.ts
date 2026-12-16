import { expect, type Page } from '@playwright/test'

/**
 * Faz login pela interface e valida explicitamente a resposta HTTP da API.
 * Se o login falhar, a mensagem inclui apenas o status HTTP — nunca o corpo
 * da resposta, que pode conter tokens.
 *
 * Devolve o accessToken da resposta do login: ele fica só em
 * memória (refresh em cookie HttpOnly), então não existe token no
 * localStorage para o teste ler depois. Quem precisa chamar a API usa
 * este retorno, sem logar de novo nem enfraquecer as asserções.
 */
export async function loginAs(page: Page, email: string, password: string) {
  await page.goto('/login', { timeout: 15_000 })
  // Timeout explícito: sem ele, waitForResponse só estoura no timeout
  // global do teste (60s) e a falha não diz onde travou.
  const loginResponsePromise = page.waitForResponse(response =>
    response.url().includes('/api/auth/login') && response.request().method() === 'POST',
    { timeout: 15_000 },
  )
  await page.getByLabel('E-mail').fill(email)
  await page.getByLabel('Senha').fill(password)
  await page.getByRole('button', { name: /Entrar na plataforma/ }).click({ timeout: 10_000 })

  const response = await loginResponsePromise
  expect(
    response.status(),
    `Falha no login de ${email}. HTTP ${response.status()} (corpo omitido por conter credenciais).`,
  ).toBe(200)

  const body = await response.json() as { accessToken?: string }
  expect(body.accessToken, `Login de ${email} não devolveu accessToken.`).toBeTruthy()
  return body.accessToken!
}
