-- Classifica faltas com aviso prévio e define a regra de pagamento individual.
ALTER TABLE app_users
  ADD COLUMN IF NOT EXISTS payroll_absence_policy VARCHAR(40) NOT NULL DEFAULT 'INTEGRAL';

DO $$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'ck_app_users_payroll_absence_policy') THEN
    ALTER TABLE app_users ADD CONSTRAINT ck_app_users_payroll_absence_policy
      CHECK (payroll_absence_policy IN ('INTEGRAL', 'WITHOUT_ABSENCES', 'WITHOUT_UNJUSTIFIED_ABSENCES'));
  END IF;
END $$;

-- As faltas antigas permanecem como falta sem aviso. Novos registros podem usar NO_SHOW_NOTICE.
CREATE INDEX IF NOT EXISTS idx_appointments_tenant_therapist_month
  ON appointments (tenant_id, therapist_id, starts_at, status);
