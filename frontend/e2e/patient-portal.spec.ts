import { test, expect } from '@playwright/test'
import { loginAs } from './helpers'

test('paciente alterna entre clínicas sem sair do portal', async ({ page }) => {
  await loginAs(page, 'joao.paciente@cliniccare.demo', 'ClinicCare@2026')
  await expect(page).toHaveURL(/\/portal/)

  const selector = page.getByLabel('Selecionar clínica')
  await expect(selector).toBeVisible()
  await expect(selector.locator('option')).toHaveCount(2)
  // O seed usa o nome completo "Clínica Horizonte ClinicCare". Localize a
  // opção pelo texto parcial e selecione pelo value para não depender do rótulo exato.
  const horizonteOption = selector.locator('option').filter({ hasText: /Clínica Horizonte/i })
  await expect(horizonteOption).toHaveCount(1)
  const horizonteTenantId = await horizonteOption.getAttribute('value')
  expect(horizonteTenantId).toBeTruthy()
  await selector.selectOption(horizonteTenantId!)
  await expect(selector).toHaveValue(horizonteTenantId!)
  await expect(page.getByText(/Clínica alterada/)).toBeVisible()
  await expect(page.getByText('Agendamentos', { exact: false }).first()).toBeVisible()
})

test('portal orienta solicitar vínculo à recepção (sem auto-vínculo)', async ({ page }) => {
  await loginAs(page, 'joao.paciente@cliniccare.demo', 'ClinicCare@2026')
  await expect(page).toHaveURL(/\/portal/)
  await expect(page.getByText(/solicite à recepção/i)).toBeVisible()
  await expect(page.getByRole('button', { name: /Vincular clínica/ })).toHaveCount(0)
})
