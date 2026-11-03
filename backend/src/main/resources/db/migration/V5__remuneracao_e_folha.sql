-- Dados de remuneração por colaborador e base da folha mensal.
ALTER TABLE app_users
  ADD COLUMN IF NOT EXISTS employment_type VARCHAR(30) NOT NULL DEFAULT 'SERVICE_PROVIDER',
  ADD COLUMN IF NOT EXISTS monthly_salary NUMERIC(12,2),
  ADD COLUMN IF NOT EXISTS hourly_rate NUMERIC(12,2);

DO $$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname='ck_app_users_employment_type') THEN
    ALTER TABLE app_users ADD CONSTRAINT ck_app_users_employment_type
      CHECK (employment_type IN ('CLT','SERVICE_PROVIDER'));
  END IF;
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname='ck_app_users_monthly_salary') THEN
    ALTER TABLE app_users ADD CONSTRAINT ck_app_users_monthly_salary
      CHECK (monthly_salary IS NULL OR monthly_salary >= 0);
  END IF;
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname='ck_app_users_hourly_rate') THEN
    ALTER TABLE app_users ADD CONSTRAINT ck_app_users_hourly_rate
      CHECK (hourly_rate IS NULL OR hourly_rate >= 0);
  END IF;
END $$;

-- Valores fictícios para a clínica de demonstração. Podem ser alterados na tela Equipe.
UPDATE app_users SET employment_type='SERVICE_PROVIDER', hourly_rate=85.00, monthly_salary=NULL
WHERE id='30000000-0000-4000-8000-000000000002';
UPDATE app_users SET employment_type='CLT', monthly_salary=3200.00, hourly_rate=NULL
WHERE id='30000000-0000-4000-8000-000000000003';

-- Um atendimento concluído fictício permite validar o cálculo por hora no ambiente de demonstração.
ALTER TABLE appointments NO FORCE ROW LEVEL SECURITY;
-- Só insere se a massa demo (db/demo) estiver presente; em produção é no-op.
INSERT INTO appointments (id,tenant_id,patient_id,therapist_id,unit_id,room,specialty_code,title,description,starts_at,ends_at,status,price,created_by)
SELECT '60000000-0000-4000-8000-000000000003','10000000-0000-4000-8000-000000000001',
        '50000000-0000-4000-8000-000000000001','30000000-0000-4000-8000-000000000002',
        '40000000-0000-4000-8000-000000000001','Sala 01','FISIO','Sessão concluída - exemplo',
        'Atendimento fictício para demonstração da folha de pagamento.',
        date_trunc('day', now()) - interval '3 days' + interval '7 hours',
        date_trunc('day', now()) - interval '3 days' + interval '8 hours',
        'COMPLETED',180.00,'30000000-0000-4000-8000-000000000001'
WHERE EXISTS (SELECT 1 FROM tenants WHERE id='10000000-0000-4000-8000-000000000001')
  AND EXISTS (SELECT 1 FROM patients WHERE id='50000000-0000-4000-8000-000000000001')
  AND EXISTS (SELECT 1 FROM app_users WHERE id='30000000-0000-4000-8000-000000000002')
ON CONFLICT (id) DO NOTHING;
ALTER TABLE appointments FORCE ROW LEVEL SECURITY;
