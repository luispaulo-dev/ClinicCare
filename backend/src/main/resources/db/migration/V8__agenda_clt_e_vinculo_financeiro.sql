-- Campos de jornada e faltas manuais para colaboradores CLT.
ALTER TABLE app_users
  ADD COLUMN IF NOT EXISTS clt_absence_count INTEGER NOT NULL DEFAULT 0,
  ADD COLUMN IF NOT EXISTS clt_absence_month VARCHAR(7),
  ADD COLUMN IF NOT EXISTS work_days VARCHAR(100),
  ADD COLUMN IF NOT EXISTS work_start_time TIME,
  ADD COLUMN IF NOT EXISTS work_end_time TIME;

UPDATE app_users
SET clt_absence_month = to_char(current_date, 'YYYY-MM'),
    work_days = COALESCE(work_days, 'MONDAY,TUESDAY,WEDNESDAY,THURSDAY,FRIDAY'),
    work_start_time = COALESCE(work_start_time, TIME '09:00'),
    work_end_time = COALESCE(work_end_time, TIME '18:00')
WHERE employment_type = 'CLT';

DO $$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'ck_app_users_clt_absence_count') THEN
    ALTER TABLE app_users ADD CONSTRAINT ck_app_users_clt_absence_count CHECK (clt_absence_count >= 0);
  END IF;
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'ck_app_users_clt_work_time') THEN
    ALTER TABLE app_users ADD CONSTRAINT ck_app_users_clt_work_time
      CHECK (work_start_time IS NULL OR work_end_time IS NULL OR work_end_time > work_start_time);
  END IF;
END $$;

-- Diferencia cancelamento feito pelo profissional de cancelamento administrativo.
-- O status é armazenado na coluna já existente e não exige conversão dos registros antigos.
CREATE INDEX IF NOT EXISTS idx_appointments_tenant_provider_status_start
  ON appointments (tenant_id, therapist_id, status, starts_at);

-- Permite associar uma despesa à pessoa colaboradora para filtrar o financeiro por regime CLT/Prestador.
ALTER TABLE financial_entries ADD COLUMN IF NOT EXISTS employee_id UUID;
DO $$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_financial_entries_employee') THEN
    ALTER TABLE financial_entries ADD CONSTRAINT fk_financial_entries_employee
      FOREIGN KEY (employee_id) REFERENCES app_users(id) ON DELETE SET NULL;
  END IF;
END $$;
CREATE INDEX IF NOT EXISTS idx_financial_entries_tenant_employee
  ON financial_entries (tenant_id, employee_id, due_date);
