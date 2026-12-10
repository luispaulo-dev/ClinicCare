import { expect, type Page } from '@playwright/test'

/**
 * Faz login pela interface e valida explicitamente a resposta HTTP da API.
 * Se o login falhar, a mensagem inclui apenas o status HTTP — nunca o corpo
 * da resposta, que pode conter tokens.
 */
export async function loginAs(page: Page, email: string, password: string) {
  await page.goto('/login')
  const loginResponsePromise = page.waitForResponse(response =>
    response.url().includes('/api/auth/login') && response.request().method() === 'POST',
  )
  await page.getByLabel('E-mail').fill(email)
  await page.getByLabel('Senha').fill(password)
  await page.getByRole('button', { name: /Entrar na plataforma/ }).click()

  const response = await loginResponsePromise
  expect(
    response.status(),
    `Falha no login de ${email}. HTTP ${response.status()} (corpo omitido por conter credenciais).`,
  ).toBe(200)
}
