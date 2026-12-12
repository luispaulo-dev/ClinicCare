# Arquitetura

## Visão geral

```text
Navegador
   │ HTTPS em produção / HTTP local
   ▼
React + TypeScript + Vite (build servido por Nginx)
   │ /api/*
   ▼
Spring Boot 3.3.5 / Java 21
   ├── Spring Security + JWT
   ├── autorização por papel/permissão
   ├── TenantScope (app.tenant_id por transação)
   ├── serviços de domínio e validação de plano
   ├── Flyway (migrações)
   └── armazenamento local de anexos
             │
             ▼
       PostgreSQL 16
       ├── tabelas tenant_id
       ├── políticas RLS + FORCE RLS
       └── papel cliniccare_app sem BYPASSRLS
```

## Multi-tenancy

A clínica é o tenant e cada registro de domínio carrega `tenant_id`. A identidade do usuário contém `tenant_id` e papel no token de acesso. O filtro JWT verifica a conta atual no banco, compara tenant, papel e identidade de paciente e bloqueia conta desativada ou clínica suspensa.

Em cada operação transacional de domínio, `TenantScope` define `app.tenant_id` usando `set_config(..., true)`. O segundo parâmetro torna a configuração local à transação. As tabelas de domínio ativam RLS e usam políticas que permitem leitura/escrita somente quando `tenant_id = app_current_tenant()`. A migration V3 ativa `FORCE ROW LEVEL SECURITY`. A API conecta como `cliniccare_app`, papel separado do usuário proprietário que executa Flyway.

`tenants`, `plans`, `app_users` e `refresh_tokens` não usam a mesma política RLS de dados clínicos: são tabelas globais de identidade/configuração. O código de aplicação limita leituras de usuários ao tenant e a autenticação verifica a correspondência do vínculo. O usuário de runtime não possui `BYPASSRLS`.

## Camadas

- `controller`: endpoints REST, entrada e autorização por método.
- `service`: regras transversais como autenticação, plano, acesso do terapeuta, auditoria e avisos.
- `domain`: entidades JPA.
- `repository`: consultas JPA.
- `security`: JWT, principal e matriz de permissões.
- `tenant`: contexto da clínica e configuração de RLS.
- `db/migration`: schema e políticas versionadas pelo Flyway.

## Estratégia de autenticação

- Access token JWT de curta duração (20 minutos por padrão).
- Refresh token aleatório com 48 bytes, armazenado no banco somente como SHA-256 e rotacionado no refresh.
- Senhas armazenadas com BCrypt (custo 12).
- Logout, troca de senha e desativação revogam refresh tokens ativos.
- O filtro consulta o usuário em cada requisição autenticada para detectar desativação e mudança de papel/tenant.

## Infraestrutura

O Compose sobe PostgreSQL, API, frontend Nginx e pgAdmin. O volume `cliniccare_pgdata` persiste dados; `cliniccare_uploads` persiste anexos; `cliniccare_pgadmin` mantém o estado do pgAdmin.
