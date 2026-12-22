import { test, expect } from '@playwright/test'

// Cadastro novo nasce pendente: a tela avisa pra confirmar o e-mail, o login
// fica barrado com o motivo na tela e o reenvio responde sem revelar se a
// conta existe. O clique no link em si é coberto pelos testes da página
// /confirmar-email — aqui o link só existe no log do servidor, fora do
// alcance do navegador.
test('cadastro novo pede confirmação de e-mail e login fica barrado até confirmar', async ({ page }) => {
  const suffix = Date.now()
  const email = `confirmacao-${suffix}@clinica.test`
  const password = 'SenhaForte#2026'

  await page.goto('/cadastro', { timeout: 15_000 })
  await page.getByLabel('Como deseja se cadastrar?').selectOption('OWNER')
  await page.getByLabel('Nome da clínica').fill(`Clínica Confirmação ${suffix}`)
  await page.getByLabel('Nome completo').fill('Maria Confirmação')
  await page.getByLabel('E-mail').fill(email)
  await page.getByLabel('Senha').fill(password)
  const registerResponsePromise = page.waitForResponse(
    response => response.url().includes('/api/auth/register') && response.request().method() === 'POST',
    { timeout: 15_000 },
  )
  await page.getByRole('button', { name: /Criar minha clínica/ }).click({ timeout: 10_000 })
  const registerResponse = await registerResponsePromise
  expect(registerResponse.status(), 'Cadastro da clínica falhou.').toBe(200)

  await expect(page.getByText(/Enviamos um link de confirmação/)).toBeVisible({ timeout: 10_000 })
  await expect(page.getByText(/Confira sua caixa de entrada/)).toBeVisible({ timeout: 10_000 })

  const resendResponsePromise = page.waitForResponse(
    response => response.url().includes('/api/auth/resend-confirmation') && response.request().method() === 'POST',
    { timeout: 15_000 },
  )
  await page.getByRole('button', { name: /Não chegou\? Reenviar confirmação/ }).click({ timeout: 10_000 })
  const resendResponse = await resendResponsePromise
  expect(resendResponse.status(), 'Reenvio da confirmação falhou.').toBe(200)
  await expect(page.getByText(/Se houver uma conta aguardando confirmação/)).toBeVisible({ timeout: 10_000 })

  await page.goto('/login', { timeout: 15_000 })
  await page.getByLabel('E-mail').fill(email)
  await page.getByLabel('Senha').fill(password)
  const loginResponsePromise = page.waitForResponse(
    response => response.url().includes('/api/auth/login') && response.request().method() === 'POST',
    { timeout: 15_000 },
  )
  await page.getByRole('button', { name: /Entrar na plataforma/ }).click({ timeout: 10_000 })
  const loginResponse = await loginResponsePromise
  expect(loginResponse.status(), 'Login sem confirmar deveria ser barrado.').toBe(403)
  await expect(page.getByText(/Confirme seu e-mail para entrar/)).toBeVisible({ timeout: 10_000 })
  await expect(page.getByRole('button', { name: /Reenviar e-mail de confirmação/ })).toBeVisible({ timeout: 10_000 })
})
