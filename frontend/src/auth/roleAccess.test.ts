import { describe, expect, it } from 'vitest'
import { canAccessRoute, getVisibleNavigation } from './roleAccess'

const paths = (role: string, soloMode = false, employmentType: string | null = null, features: Record<string, boolean> | null = null) => {
  const nav = getVisibleNavigation({ role, employmentType }, features, soloMode)
  return [...nav.links, ...nav.management].map(item => item.to)
}

describe('visibilidade da navegação por perfil', () => {
  it('proprietário de clínica com equipe acessa todos os módulos administrativos', () => {
    expect(paths('CLINIC_OWNER')).toEqual(expect.arrayContaining([
      '/app', '/app/pacientes', '/app/equipe', '/app/agenda', '/app/prontuarios',
      '/app/financeiro', '/app/relatorios', '/app/cadastros', '/app/plano', '/app/configuracoes',
    ]))
  })

  it('proprietário autônomo não recebe menu de equipe', () => {
    const visible = paths('CLINIC_OWNER', true)
    expect(visible).toContain('/app/agenda')
    expect(visible).toContain('/app/prontuarios')
    expect(visible).not.toContain('/app/equipe')
  })

  it('administrador possui gestão, mas coordenação não recebe plano nem configurações', () => {
    expect(paths('CLINIC_ADMIN')).toContain('/app/configuracoes')
    expect(paths('COORDINATOR')).toContain('/app/cadastros')
    expect(paths('COORDINATOR')).not.toContain('/app/configuracoes')
    expect(paths('COORDINATOR')).not.toContain('/app/plano')
  })

  it('menor privilégio: admin/coordenação sem prontuário; coordenação sem financeiro', () => {
    expect(paths('CLINIC_ADMIN')).not.toContain('/app/prontuarios')
    expect(paths('CLINIC_ADMIN')).toContain('/app/financeiro')
    expect(paths('COORDINATOR')).not.toContain('/app/prontuarios')
    expect(paths('COORDINATOR')).not.toContain('/app/financeiro')
    expect(paths('COORDINATOR')).toContain('/app/relatorios')
    expect(paths('COORDINATOR')).toContain('/app/equipe')
  })

  it('guarda de rota bloqueia URL direta proibida e respeita feature/solo', () => {
    expect(canAccessRoute({ role: 'RECEPTIONIST' }, '/app/financeiro', null, false)).toBe(false)
    expect(canAccessRoute({ role: 'CLINIC_ADMIN' }, '/app/prontuarios/123', null, false)).toBe(false)
    expect(canAccessRoute({ role: 'THERAPIST', employmentType: 'CLT' }, '/app/minha-producao', null, false)).toBe(false)
    expect(canAccessRoute({ role: 'CLINIC_OWNER' }, '/app/equipe', null, true)).toBe(false)
    expect(canAccessRoute({ role: 'CLINIC_OWNER' }, '/app/financeiro', { financeiro: false }, false)).toBe(false)
    expect(canAccessRoute({ role: 'CLINIC_OWNER' }, '/app/financeiro', null, false)).toBe(true)
  })

  it('recepção só recebe visão geral, pacientes e agenda', () => {
    expect(paths('RECEPTIONIST')).toEqual(['/app', '/app/pacientes', '/app/agenda'])
  })

  it('apoio recebe apenas a agenda administrativa simplificada', () => {
    expect(paths('STAFF')).toEqual(['/app/agenda'])
  })

  it('terapeuta não recebe financeiro, equipe nem configurações', () => {
    const visible = paths('THERAPIST', false, 'SERVICE_PROVIDER')
    expect(visible).toContain('/app/minha-producao')
    expect(visible).toContain('/app/prontuarios')
    expect(visible).not.toContain('/app/financeiro')
    expect(visible).not.toContain('/app/equipe')
    expect(visible).not.toContain('/app/configuracoes')
  })

  it('terapeuta CLT não recebe a página de produção PJ', () => {
    expect(paths('THERAPIST', false, 'CLT')).not.toContain('/app/minha-producao')
  })

  it('paciente e superadmin não recebem a navegação da clínica', () => {
    expect(paths('PATIENT')).toEqual([])
    expect(paths('SUPER_ADMIN')).toEqual([])
  })

  it('recursos financeiros e prontuário respeitam os recursos do plano', () => {
    expect(paths('CLINIC_OWNER', false, null, { financeiro: false, prontuario: true })).not.toContain('/app/financeiro')
    expect(paths('CLINIC_OWNER', false, null, { financeiro: true, prontuario: false })).not.toContain('/app/prontuarios')
  })
})


describe('casos de limite da navegação', () => {
  it('não exibe menus para visitante sem usuário autenticado', () => {
    expect(getVisibleNavigation(null, null, false)).toEqual({ links: [], management: [] })
  })

  it('não libera módulos para papel desconhecido', () => {
    expect(paths('UNKNOWN_ROLE')).toEqual([])
  })

  it('mantém os módulos habilitados quando o mapa de recursos não foi carregado', () => {
    expect(paths('CLINIC_OWNER', false, null, null)).toContain('/app/financeiro')
    expect(paths('CLINIC_OWNER', false, null, null)).toContain('/app/prontuarios')
  })

  it('oculta recursos cujo valor é false e não presume recurso ausente como habilitado', () => {
    const nav = getVisibleNavigation({ role: 'CLINIC_OWNER' }, { financeiro: true }, false)
    const visible = [...nav.links, ...nav.management].map(item => item.to)
    expect(visible).toContain('/app/financeiro')
    expect(visible).not.toContain('/app/prontuarios')
    expect(visible).not.toContain('/app/relatorios')
  })

  it('não oculta agenda ou pacientes no modo autônomo', () => {
    const visible = paths('CLINIC_OWNER', true)
    expect(visible).toContain('/app/pacientes')
    expect(visible).toContain('/app/agenda')
  })

  it('só oferece Minha produção ao terapeuta prestador de serviço', () => {
    expect(paths('THERAPIST', false, 'SERVICE_PROVIDER')).toContain('/app/minha-producao')
    expect(paths('THERAPIST', false, 'CLT')).not.toContain('/app/minha-producao')
    expect(paths('THERAPIST', false, null)).not.toContain('/app/minha-producao')
  })

  it('não mostra gestão a perfis operacionais', () => {
    for (const role of ['THERAPIST', 'RECEPTIONIST', 'STAFF', 'PATIENT', 'SUPER_ADMIN']) {
      expect(getVisibleNavigation({ role }, null, false).management).toEqual([])
    }
  })
})
