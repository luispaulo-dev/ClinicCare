-- Lock otimista: impede alterar prontuário após assinatura e lançamento
-- financeiro após baixa em transações concorrentes (conflito vira HTTP 409).
ALTER TABLE clinical_records ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE financial_entries ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 0;
