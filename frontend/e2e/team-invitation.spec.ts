import { test, expect } from '@playwright/test'
import { loginAs } from './helpers'

test('convite aberto na sessão do proprietário exige troca explícita e mantém o token', async ({ page }) => {
  await loginAs(page, 'proprietaria@cliniccare.demo', 'ClinicCare@2026')
  await expect(page).toHaveURL(/\/app/)

  const accessToken = await page.evaluate(() => localStorage.getItem('cliniccare.access'))
  expect(accessToken).toBeTruthy()
  const response = await page.request.post('/api/team/invitations', {
    headers: { Authorization: `Bearer ${accessToken}` },
    data: { role: 'THERAPIST' },
  })
  expect(response.ok()).toBeTruthy()
  const invitation = await response.json() as { id: string; link: string }
  try {
    const token = new URL(invitation.link).searchParams.get('convite')
    expect(token).toBeTruthy()
    await page.goto(`/cadastro?convite=${encodeURIComponent(token!)}`)
    await expect(page.getByRole('heading', { name: 'Convite recebido' })).toBeVisible()
    await expect(page.getByText('Clínica Modelo ClinicCare')).toBeVisible()
    await page.getByRole('button', { name: /Sair e continuar com o convite/ }).click()
    await expect(page.getByLabel('Nome completo')).toBeVisible()
    await expect(page.getByText('Convite de funcionário')).toBeVisible()
  } finally {
    // O convite é deliberadamente revogado após o cenário para não contaminar a
    // clínica persistente em execuções sucessivas da suíte E2E.
    const cleanup = await page.request.delete(`/api/team/invitations/${invitation.id}`, {
      headers: { Authorization: `Bearer ${accessToken}` },
    })
    expect([200, 404]).toContain(cleanup.status())
  }
})
