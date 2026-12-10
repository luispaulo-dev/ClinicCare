import { test, expect } from '@playwright/test'
import { loginAs } from './helpers'

type Account = { role: string; email: string; password: string; url: RegExp; visible: string[]; hidden: string[] }
const accounts: Account[] = [
  { role: 'proprietário', email: 'proprietaria@cliniccare.demo', password: 'ClinicCare@2026', url: /\/app/, visible: ['Visão geral','Pacientes','Equipe','Agenda','Prontuários','Financeiro','Relatórios','Cadastros e setores','Plano e assinatura','Configurações'], hidden: [] },
  { role: 'administrador', email: 'clinic_admin1.clinica1@cliniccare.demo', password: 'ClinicCare@2026', url: /\/app/, visible: ['Visão geral','Pacientes','Equipe','Agenda','Financeiro','Relatórios','Cadastros e setores','Plano e assinatura','Configurações'], hidden: ['Prontuários'] },
  { role: 'coordenação', email: 'coordinator1.clinica1@cliniccare.demo', password: 'ClinicCare@2026', url: /\/app/, visible: ['Visão geral','Pacientes','Equipe','Agenda','Relatórios','Cadastros e setores'], hidden: ['Prontuários','Financeiro','Configurações','Plano e assinatura'] },
  { role: 'terapeuta', email: 'terapeuta@cliniccare.demo', password: 'ClinicCare@2026', url: /\/app/, visible: ['Visão geral','Pacientes','Agenda','Prontuários'], hidden: ['Equipe','Financeiro','Relatórios','Configurações'] },
  { role: 'recepção', email: 'recepcao@cliniccare.demo', password: 'ClinicCare@2026', url: /\/app/, visible: ['Visão geral','Pacientes','Agenda'], hidden: ['Equipe','Prontuários','Financeiro','Relatórios','Configurações'] },
  { role: 'apoio', email: 'staff1.clinica1@cliniccare.demo', password: 'ClinicCare@2026', url: /\/app\/agenda/, visible: ['Agenda'], hidden: ['Pacientes','Equipe','Prontuários','Financeiro','Relatórios','Configurações'] },
  { role: 'paciente', email: 'joao.paciente@cliniccare.demo', password: 'ClinicCare@2026', url: /\/portal/, visible: [], hidden: ['Equipe','Financeiro','Relatórios','Configurações'] },
  { role: 'autônomo', email: 'autonomo.ana@cliniccare.demo', password: 'ClinicCare@2026', url: /\/app/, visible: ['Visão geral','Pacientes','Agenda','Prontuários','Financeiro','Relatórios'], hidden: ['Equipe'] },
]

for (const account of accounts) {
  test(`login e navegação para ${account.role}`, async ({ page }) => {
    await loginAs(page, account.email, account.password)
    await expect(page).toHaveURL(account.url)

    // As verificações devem olhar somente o menu lateral. A busca global podia
    // confundir o link "Meu perfil" (nome acessível inclui "Equipe de apoio")
    // com o item de navegação "Equipe".
    const sideNavigation = page.locator('.side-nav')
    if (account.role === 'paciente') {
      // O portal do paciente tem cabeçalho próprio e não deve renderizar o menu do app.
      await expect(sideNavigation).toHaveCount(0)
    } else {
      await expect(sideNavigation).toBeVisible()
      for (const label of account.visible) {
        await expect(sideNavigation.getByRole('link', { name: label, exact: false }).first()).toBeVisible()
      }
      for (const label of account.hidden) {
        await expect(sideNavigation.getByRole('link', { name: label, exact: false })).toHaveCount(0)
      }
    }
  })
}

test('superadmin acessa a área de administração da plataforma quando configurado', async ({ page }) => {
  const email = process.env.E2E_SUPER_ADMIN_EMAIL
  const password = process.env.E2E_SUPER_ADMIN_PASSWORD
  test.skip(!email || !password, 'Configure E2E_SUPER_ADMIN_EMAIL e E2E_SUPER_ADMIN_PASSWORD para habilitar este cenário.')
  await loginAs(page, email!, password!)
  await expect(page).toHaveURL(/\/admin/)
  await expect(page.getByText(/clínicas|tenants/i).first()).toBeVisible()
})
