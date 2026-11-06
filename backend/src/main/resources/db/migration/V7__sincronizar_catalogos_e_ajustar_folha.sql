-- Os cadastros legados de setores e especialidades vivem em tabelas próprias,
-- enquanto a tela de Cadastros e estrutura lê catalog_records. Copiamos os
-- registros existentes para o catálogo sem remover nem alterar a origem.
ALTER TABLE sectors NO FORCE ROW LEVEL SECURITY;
ALTER TABLE specialties NO FORCE ROW LEVEL SECURITY;
ALTER TABLE catalog_records NO FORCE ROW LEVEL SECURITY;

INSERT INTO catalog_records (tenant_id, category, name, payload, active)
SELECT s.tenant_id, 'sectors', s.name,
       jsonb_build_object('description', COALESCE(s.description, ''), 'source', 'sectors'),
       s.active
FROM sectors s
WHERE NOT EXISTS (
    SELECT 1 FROM catalog_records c
    WHERE c.tenant_id = s.tenant_id
      AND c.category = 'sectors'
      AND lower(c.name) = lower(s.name)
);

INSERT INTO catalog_records (tenant_id, category, name, payload, active)
SELECT sp.tenant_id, 'specialties', sp.name,
       jsonb_build_object('code', sp.code, 'source', 'specialties'),
       sp.active
FROM specialties sp
WHERE NOT EXISTS (
    SELECT 1 FROM catalog_records c
    WHERE c.tenant_id = sp.tenant_id
      AND c.category = 'specialties'
      AND lower(c.name) = lower(sp.name)
);

ALTER TABLE sectors FORCE ROW LEVEL SECURITY;
ALTER TABLE specialties FORCE ROW LEVEL SECURITY;
ALTER TABLE catalog_records FORCE ROW LEVEL SECURITY;

-- A regra anterior remunerava faltas com aviso e descontava faltas sem aviso.
-- A nova regra solicitada faz o inverso: desconta as justificadas e paga as injustificadas.
ALTER TABLE app_users DROP CONSTRAINT IF EXISTS ck_app_users_payroll_absence_policy;
UPDATE app_users
SET payroll_absence_policy = 'WITHOUT_JUSTIFIED_ABSENCES'
WHERE payroll_absence_policy = 'WITHOUT_UNJUSTIFIED_ABSENCES';
ALTER TABLE app_users
  ADD CONSTRAINT ck_app_users_payroll_absence_policy
  CHECK (payroll_absence_policy IN ('INTEGRAL', 'WITHOUT_ABSENCES', 'WITHOUT_JUSTIFIED_ABSENCES'));
