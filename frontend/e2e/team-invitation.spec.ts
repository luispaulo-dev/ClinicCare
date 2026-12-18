import { test, expect } from '@playwright/test'
import { loginAs } from './helpers'

test('convite aberto na sessão do proprietário exige troca explícita e mantém o token', async ({ page, request }) => {
  const accessToken = await loginAs(page, 'proprietaria@cliniccare.demo', 'ClinicCare@2026')
  await expect(page).toHaveURL(/\/app/, { timeout: 10_000 })

  expect(accessToken).toBeTruthy()
  // Chamadas de API pelo fixture `request`, não por `page.request`: o
  // page.request compartilha o jar de cookies do contexto do navegador e
  // sincroniza cookies com a página a cada chamada. Depois do logout (que
  // limpa o cookie de refresh), a chamada seguinte por page.request já
  // pendurou até o timeout global do teste duas vezes seguidas, sem o
  // timeout da requisição disparar. O fixture `request` é um
  // APIRequestContext isolado, com jar próprio: aqui só o header
  // Authorization importa, nenhum cookie precisa atravessar.
  const response = await request.post('/api/team/invitations', {
    headers: { Authorization: `Bearer ${accessToken}` },
    data: { role: 'THERAPIST' },
    timeout: 15_000,
  })
  expect(response.ok()).toBeTruthy()
  const invitation = await response.json() as { id: string; link: string }
  try {
    const token = new URLSearchParams(new URL(invitation.link).hash.replace(/^#/, '')).get('convite')
    expect(token).toBeTruthy()
    await page.goto(`/cadastro#convite=${encodeURIComponent(token!)}`, { timeout: 15_000 })
    await expect(page.getByRole('heading', { name: 'Convite recebido' })).toBeVisible({ timeout: 10_000 })
    await expect(page.getByText('Clínica Modelo ClinicCare')).toBeVisible({ timeout: 10_000 })
    // Espera a resposta do logout explicitamente: se o POST /auth/logout
    // travar, o teste falha aqui, nesta linha e em 15s, em vez de estourar
    // o timeout global de 60s numa chamada posterior do cleanup.
    const logoutResponsePromise = page.waitForResponse(
      response => response.url().includes('/api/auth/logout') && response.request().method() === 'POST',
      { timeout: 15_000 },
    )
    await page.getByRole('button', { name: /Sair e continuar com o convite/ }).click({ timeout: 10_000 })
    const logoutResponse = await logoutResponsePromise
    expect(logoutResponse.status(), 'Logout ao continuar com o convite falhou.').toBe(200)
    await expect(page.getByLabel('Nome completo')).toBeVisible({ timeout: 10_000 })
    await expect(page.getByText('Convite de funcionário')).toBeVisible({ timeout: 10_000 })
  } finally {
    // O convite é deliberadamente revogado após o cenário para não contaminar a
    // clínica persistente em execuções sucessivas da suíte E2E.
    // O accessToken original NÃO serve aqui: o clique em "Sair e continuar com
    // o convite" faz logout no backend, que revoga o refresh e incrementa o
    // auth_version da conta, invalidando esse token (401). Por isso o cleanup
    // reloga pela API e usa um token novo.
    const relogin = await request.post('/api/auth/login', {
      data: { email: 'proprietaria@cliniccare.demo', password: 'ClinicCare@2026' },
      timeout: 15_000,
    })
    expect(relogin.status(), 'Relogin do cleanup falhou.').toBe(200)
    const { accessToken: freshToken } = await relogin.json() as { accessToken?: string }
    expect(freshToken, 'Relogin do cleanup não devolveu accessToken.').toBeTruthy()
    const cleanup = await request.delete(`/api/team/invitations/${invitation.id}`, {
      headers: { Authorization: `Bearer ${freshToken}` },
      timeout: 10_000,
    })
    expect(cleanup.status(), 'Revogação do convite no cleanup falhou.').toBe(200)
  }
})
