-- Corrige lançamentos criados pela versão anterior com tipos incompatíveis.
-- Flyway executa como proprietário das tabelas; removemos FORCE apenas durante
-- esta atualização pontual para que a política RLS não esconda linhas da migração.
ALTER TABLE financial_entries NO FORCE ROW LEVEL SECURITY;
UPDATE financial_entries SET entry_type = 'INCOME' WHERE entry_type = 'RECEIVABLE';
UPDATE financial_entries SET entry_type = 'EXPENSE' WHERE entry_type = 'PAYABLE';
ALTER TABLE financial_entries FORCE ROW LEVEL SECURITY;
