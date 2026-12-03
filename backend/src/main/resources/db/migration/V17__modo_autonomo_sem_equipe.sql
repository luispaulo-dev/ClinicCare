-- ClinicCare v18: distingue clínicas com equipe de profissionais autônomos sem equipe.
-- O padrão TEAM preserva o comportamento de todas as clínicas já cadastradas.
ALTER TABLE tenants
    ADD COLUMN IF NOT EXISTS operating_mode VARCHAR(20) NOT NULL DEFAULT 'TEAM';

ALTER TABLE tenants
    DROP CONSTRAINT IF EXISTS ck_tenants_operating_mode;

ALTER TABLE tenants
    ADD CONSTRAINT ck_tenants_operating_mode
    CHECK (operating_mode IN ('TEAM', 'SOLO'));

CREATE INDEX IF NOT EXISTS idx_tenants_operating_mode
    ON tenants (operating_mode, status);
