-- ClinicCare v21.6: planos comerciais e limite por profissional.
ALTER TABLE plans ADD COLUMN IF NOT EXISTS annual_price NUMERIC(12,2);
ALTER TABLE plans ADD COLUMN IF NOT EXISTS max_professionals INTEGER NOT NULL DEFAULT 2147483647;

UPDATE plans SET active = FALSE WHERE code IN ('BASIC','PRO','ENTERPRISE');

INSERT INTO plans(code,name,description,monthly_price,annual_price,max_users,max_patients,max_professionals,features,active)
VALUES
 ('SOLO','Solo','Para o profissional que atende sozinho: agenda, prontuário, portal e financeiro simples.',59.00,49.00,2147483647,2147483647,1,'{"agenda":true,"prontuario":true,"portal":true,"financeiro":true,"relatorios":false,"recepcao":false,"folha":false,"centros_custo":false,"multiunidade":false,"api":false,"suporte_prioritario":false}'::jsonb,TRUE),
 ('CONSULTORIO','Consultório','Para consultórios com até três profissionais, recepção e relatórios.',129.00,109.00,2147483647,2147483647,3,'{"agenda":true,"prontuario":true,"portal":true,"financeiro":true,"relatorios":true,"recepcao":true,"folha":false,"centros_custo":false,"multiunidade":false,"api":false,"suporte_prioritario":false}'::jsonb,TRUE),
 ('CLINICA','Clínica','Plano completo para clínicas com até oito profissionais.',279.00,232.00,2147483647,2147483647,8,'{"agenda":true,"prontuario":true,"portal":true,"financeiro":true,"relatorios":true,"recepcao":true,"folha":true,"centros_custo":true,"multiunidade":false,"api":false,"suporte_prioritario":false}'::jsonb,TRUE),
 ('REDE','Rede','Para operações com até vinte profissionais e múltiplas unidades.',549.00,457.00,2147483647,2147483647,20,'{"agenda":true,"prontuario":true,"portal":true,"financeiro":true,"relatorios":true,"recepcao":true,"folha":true,"centros_custo":true,"multiunidade":true,"api":true,"suporte_prioritario":true}'::jsonb,TRUE)
ON CONFLICT (code) DO UPDATE SET name=EXCLUDED.name,description=EXCLUDED.description,monthly_price=EXCLUDED.monthly_price,annual_price=EXCLUDED.annual_price,max_users=EXCLUDED.max_users,max_patients=EXCLUDED.max_patients,max_professionals=EXCLUDED.max_professionals,features=EXCLUDED.features,active=TRUE;

-- Migra assinaturas legadas para a opção mais próxima; trials passam ao plano Clínica.
UPDATE subscriptions s SET plan_id = p.id
FROM plans p
WHERE p.code = CASE
  WHEN s.status = 'TRIAL' THEN 'CLINICA'
  WHEN (SELECT code FROM plans old_plan WHERE old_plan.id=s.plan_id)='BASIC' THEN 'SOLO'
  WHEN (SELECT code FROM plans old_plan WHERE old_plan.id=s.plan_id)='PRO' THEN 'CLINICA'
  WHEN (SELECT code FROM plans old_plan WHERE old_plan.id=s.plan_id)='ENTERPRISE' THEN 'REDE'
  ELSE (SELECT code FROM plans old_plan WHERE old_plan.id=s.plan_id)
END;
