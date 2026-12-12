# Plano de testes automatizados — ClinicCare

**Base:** versão 19  
**Objetivo:** estabelecer uma suíte reproduzível para regras de negócio, integração com PostgreSQL/RLS, contratos HTTP, navegação por perfil e jornadas críticas no navegador.

> **Importante:** incluir uma suíte não significa que o sistema já esteja integralmente validado. A suíte desta versão é uma base inicial executável e deve crescer até cobrir todas as regras listadas no `ROADMAP_TESTES_MANUAIS.md`. Um teste só é considerado aprovado depois de executado e ter resultado registrado.

## 1. Pirâmide de testes

| Camada | Ferramenta | Onde fica | O que deve provar |
|---|---|---|---|
| Unitário backend | JUnit 5, Mockito, Spring Test | `backend/src/test/java` | Regras isoladas, matriz de permissões, transições de status, vínculo multi-clínica e políticas |
| Integração backend | Spring Boot Test, MockMvc, Testcontainers PostgreSQL 16 | `backend/src/test/java/.../integration` | API real com Spring Security, JPA, Flyway, PostgreSQL, RLS, migrations e seeds |
| Unitário frontend | Vitest | `frontend/src/**/*.test.ts(x)` | Helpers puros, regras de apresentação e visibilidade por role/plano |
| Ponta a ponta (E2E) | Playwright Chromium | `frontend/e2e` | Jornadas reais no navegador: login, menus por perfil, troca de clínica e convite |
| Build/infra | Maven, TypeScript, Vite, Docker Compose | scripts abaixo | Compilação e subida coerente dos serviços |
| Manual exploratório | roteiro por papel e módulo | `ROADMAP_TESTES_MANUAIS.md` | Comportamentos visuais, exceções, usabilidade, fluxos completos e bugs não previstos |

## 2. Testes incluídos nesta versão

### 2.1 Backend — unitários

- `PermissionGuardTest`: permissões fundamentais e negação por ausência de papel.
- `DashboardAndCoordinatorAccessTest`: regras de acesso da Visão geral e coordenação.
- `JwtInstanceIsolationTest`: isolamento da identidade/contexto de sessão.
- `PatientPortalMembershipAccessTest`: validação de vínculo exato entre usuário, clínica e cadastro local do paciente.
- `PermissionGuardTest` + `RolePermissionMatrixCoverageTest`: matriz explícita para proprietário, administrador, coordenação, terapeuta, recepção, apoio, paciente e superadministrador; separa `canSchedule` de `canUpdateAppointmentStatus`.
- `AppointmentStatusPolicyTest`: bloqueio de início/conclusão/falta antes do horário, papéis autorizados e imutabilidade de estados finais.

A regra de transição de status foi extraída para `AppointmentStatusPolicy`, usada pelo controller e testada com relógio determinístico fornecido ao método. Isso evita testar somente uma cópia da regra no teste.

### 2.2 Backend — integração PostgreSQL

`PostgresApiIntegrationTest` usa PostgreSQL 16 via Testcontainers e executa o contexto Spring, Flyway, autenticação e endpoints com MockMvc. Cenários incluídos:

1. Health, migrations/seeds, login e leitura de clínica autenticada.
2. Senha inválida, geração/prévia de convite, registro pendente e bloqueio de login antes da aprovação.
3. Conta de paciente vinculada a duas clínicas, listagem de vínculos, troca de contexto/token e leitura do portal no novo tenant.
4. Tentativa de ler paciente de outra clínica.
5. Matriz de negação: coordenação sem escrita financeira, terapeuta sem financeiro/sem paciente não vinculado, recepção sem financeiro/equipe, apoio sem pacientes e administrador sem criar agendamento.
6. Paciente limitado ao portal, sem acesso a endpoints administrativos.

O Testcontainers usa PostgreSQL 16 real e **não está configurado para pular a classe** quando Docker não está disponível. O teste deve falhar explicitamente se o socket Docker não puder ser acessado; isso evita um `BUILD SUCCESS` enganoso com todos os testes de integração ignorados. A configuração `backend/src/test/resources/docker-java.properties` força a API 1.44 para compatibilidade com Docker Engine recente.

### 2.3 Frontend — unitários

`frontend/src/auth/roleAccess.test.ts` cobre a visibilidade do menu de proprietário com equipe, proprietário autônomo, administrador, coordenação, recepção, terapeuta CLT/PJ, apoio e paciente, além de restrição por recurso do plano. A regra está isolada em `getVisibleNavigation`, consumida pelo `AppLayout`.

### 2.4 Frontend — ponta a ponta

Specs Playwright:

- `roles-navigation.spec.ts`: login e navegação para os perfis semeados; superadmin é opcional e habilitado por variáveis de ambiente.
- `patient-portal.spec.ts`: alternância de clínica e abertura do painel para vínculo de outra clínica.
- `appointments-policy.spec.ts`: usa a interface para autenticar e testa contra a API integrada a criação de atendimento, rejeição de conclusão antecipada, conflito de horário e persistência do status; remove o agendamento de teste ao final.
- `team-invitation.spec.ts`: criação de convite pela API, abertura do link com a sessão do proprietário e continuidade do cadastro depois de sair.

Os specs existentes são smoke/E2E de jornadas críticas. Eles **não representam ainda uma cobertura E2E de todas as telas e operações CRUD**; a expansão necessária está na seção 7 e no roadmap manual.

## 3. Pré-requisitos de execução

- Java 21.
- Maven 3.9+.
- Node.js 22 e npm 10+.
- Docker Engine e Docker Compose v2 para Testcontainers e E2E integrado.
- Chromium instalado pelo Playwright.
- Para os E2E, aplicação local acessível em `http://localhost:5174` e API em `http://localhost:8080`.

Não execute testes de integração contra um banco com dados importantes. O Testcontainers cria um banco descartável; a execução E2E usa a instância local indicada e pode criar convites/registros. Prefira uma cópia ou ambiente de demonstração.

## 4. Comandos — execução local

### 4.1 Backend: unitários + integração

```bash
cd backend
mvn test
```

Relatórios JUnit ficam em `backend/target/surefire-reports/`; cobertura JaCoCo fica em `backend/target/site/jacoco/index.html`.

Para executar somente os unitários sem a classe de PostgreSQL:

```bash
mvn -Dtest='*Test,!PostgresApiIntegrationTest' test
```

Para forçar a classe de integração (Docker precisa estar ativo):

```bash
mvn -Dtest=PostgresApiIntegrationTest test
```

### 4.2 Frontend: unitários e build

```bash
cd frontend
npm install
npm test
npm run build
```

Para acompanhar unitários durante desenvolvimento:

```bash
npm run test:watch
```

### 4.3 Subir ambiente de demonstração

Na raiz do projeto:

```bash
sudo docker compose up -d --build --force-recreate
sudo docker compose ps
sudo docker compose logs --tail=200 api frontend db
```

Confirme `http://localhost:8080/actuator/health` e `http://localhost:5174`. Não use `docker compose down -v` no banco que contém dados que deseja preservar.

### 4.4 E2E no navegador

```bash
cd frontend
npx playwright install chromium
E2E_BASE_URL=http://localhost:5174 npm run test:e2e
```

Relatório HTML:

```bash
npx playwright show-report playwright-report
```

Para incluir SuperAdmin, configure no ambiente antes de executar:

```bash
export E2E_SUPER_ADMIN_EMAIL='admin@exemplo.local'
export E2E_SUPER_ADMIN_PASSWORD='senha-local-configurada-no-env'
E2E_BASE_URL=http://localhost:5174 npm run test:e2e
```

Nunca grave credenciais reais no repositório ou nos relatórios compartilhados.

## 5. Comandos — execução via Docker

A imagem final do frontend é Nginx; não possui Node/npm/Vitest/Playwright. A imagem final da API é JRE; não possui Maven. Por isso, **não** use `docker compose exec frontend npm test` nem `docker compose exec api mvn test`. Use containers temporários de ferramentas, montando o código do projeto.

Na raiz do projeto, com Docker Engine ativo, execute o backend (unitários + integração):

```bash
sudo bash scripts/test-backend-docker.sh
```

O script usa um container temporário Maven/Java 21, monta o socket Docker e executa o runner na rede `host` do Linux, com `TESTCONTAINERS_HOST_OVERRIDE=127.0.0.1`. Isso é intencional: o runner precisa alcançar as portas aleatórias publicadas pelo Docker para PostgreSQL e Ryuk. Na v20.1 o runner estava na rede bridge e apontava para `host.docker.internal`; no Linux Mint do usuário, o acesso a `host.docker.internal:32768` expirou durante o registro no Ryuk. Com `--network host`, o runner compartilha a rede do host e alcança as portas publicadas em loopback.

O socket Docker é necessário porque Testcontainers sobe um PostgreSQL descartável. O arquivo `backend/src/test/resources/docker-java.properties` configura `api.version=1.44` para evitar o fallback antigo `1.32` recusado pelo Docker Engine recente. O script pressupõe Docker Engine Linux (como Linux Mint/Ubuntu); não use `docker compose exec api mvn test`, pois a imagem final da API contém apenas JRE, não Maven.

Para rodar os testes unitários, cobertura e build do frontend em container Node (somente depois de o backend estar verde):

```bash
sudo docker run --rm \
  -v "$PWD/frontend:/workspace" \
  -v cliniccare_v20_node_modules:/workspace/node_modules \
  -v cliniccare_v20_npm_cache:/root/.npm \
  -w /workspace \
  node:22-bookworm \
  bash -lc 'npm install --no-audit --no-fund && npm test && npm run test:coverage && npm run build'
```

Para E2E com Chromium, mantenha a aplicação ativa em `http://localhost:5174` e execute: 

```bash
sudo docker run --rm --network host --ipc=host \
  -v "$PWD/frontend:/workspace" \
  -v cliniccare_v20_node_modules:/workspace/node_modules \
  -v cliniccare_v20_npm_cache:/root/.npm \
  -v cliniccare_v20_playwright_cache:/root/.cache/ms-playwright \
  -w /workspace \
  -e E2E_BASE_URL=http://127.0.0.1:5174 \
  node:22-bookworm \
  bash -lc 'npm install --no-audit --no-fund && npx playwright install --with-deps chromium && npm run test:e2e'
```

Não apague volumes com `docker compose down -v`. Os volumes de cache dos comandos acima são separados do banco de dados da aplicação.

## 6. Critérios de aceite automatizado

Um pipeline de integração contínua deverá, no mínimo:

1. Executar `mvn test` e publicar relatório Surefire.
2. Falhar se houver testes unitários falhos.
3. Confirmar explicitamente se Testcontainers executou; se não houver Docker, marcar a etapa de integração como não executada, nunca como aprovada.
4. Executar `npm ci` quando houver `package-lock.json` versionado (até lá, usar `npm install`).
5. Executar `npm test` e `npm run build`.
6. Subir a stack e validar health da API e disponibilidade da SPA.
7. Executar `npm run test:e2e` e armazenar traces/screenshots quando falhar.
8. Guardar versão do commit, ambiente, navegador, data/hora, duração, testes executados, pulados e falhos.

Critério funcional inicial: zero falhas nos testes da suíte; todas as rotas críticas com teste positivo e negativo; nenhum acesso cross-tenant; nenhum usuário com escopo maior que seu papel. Não declarar “100% coberto” somente por quantidade de testes ou build verde.

## 7. Lacunas de automação que devem virar histórias de teste

A suíte incluída ainda não automatiza todos os módulos. Próximas entregas recomendadas, nesta ordem:

| Prioridade | Testes a acrescentar | Cobertura alvo |
|---|---|---|
| P0 | CRUD de paciente, vínculo profissional, consentimento, exportação e anonimização | serviço + API PostgreSQL |
| P0 | CRUD de agendamento, colisão paciente/profissional/sala, recorrência, mudança de status e horário futuro | serviço + API PostgreSQL + E2E |
| P0 | Prontuário por tipo, assinatura/hash, imutabilidade, upload/download/exclusão e tenant | API + integração de filesystem |
| P0 | Convites expirados, revogados, usados, função/clínica adulteradas e aprovação/ativação | API + E2E |
| P0 | RLS para todas as tabelas tenantizadas e acesso a anexos/financeiro | PostgreSQL integration |
| P1 | Financeiro: filtros, status, baixa, bloqueio de edição/exclusão de pagos, resumo e CSV | API + E2E |
| P1 | Folha CLT fixa, PJ por hora, faltas, intervalos de datas e exportação | unitário + API |
| P1 | Calendário público: datas/horas ocupadas, privacidade e corrida de duas solicitações simultâneas | API + E2E |
| P1 | Catálogos, unidades, centros de custo, planos e limites | API + E2E |
| P1 | Relatórios, notificações, auditoria, anexos e perfil/foto | API + E2E |
| P2 | SuperAdmin, suspensão/reativação e cobrança simulada | API + E2E |
| P2 | Responsividade, acessibilidade, tema claro/escuro e navegação por teclado | Playwright + teste manual assistido |

## 8. Como adicionar um teste novo

### Backend unitário

1. Coloque a classe em `backend/src/test/java` no pacote do serviço ou regra.
2. Use JUnit 5; use Mockito para colaboradores externos.
3. Teste resultado positivo, regra de fronteira, dado inválido e acesso negado.
4. Não use `Instant.now()` em regra sensível a tempo; injete ou passe um instante determinístico.
5. Execute `mvn test`.

### Backend integração

1. Adicione cenário a `PostgresApiIntegrationTest` ou crie classe específica em `.../integration`.
2. Faça requisições por MockMvc, autenticando-se com os usuários de demonstração ou criando dados no próprio teste.
3. Teste também a resposta negativa e o tenant divergente.
4. Use apenas dados descartáveis e UUIDs criados pelo próprio cenário.
5. Execute com Docker ativo e confirme que Testcontainers não foi ignorado.

### Frontend unitário

1. Extraia regra determinística para helper/hook puro quando isso melhorar manutenção.
2. Crie arquivo `*.test.ts` ao lado do módulo.
3. Cubra roles, estado vazio, erro e feature gating.
4. Execute `npm test`.

### E2E

1. Crie spec em `frontend/e2e`.
2. Use login real e interação com a interface; API pode criar fixture quando o objetivo do teste não for testar o cadastro.
3. Não dependa de texto/ordem mutável sem seletor acessível (`getByRole`, `getByLabel`).
4. Prepare e limpe os dados do cenário ou use registros identificados por execução.
5. Execute em Chromium e inspecione trace quando falhar.

## 9. Regra de reporte

Cada execução manual/automatizada deve registrar:

- ID do caso e versão do ClinicCare.
- Perfil usado e tenant ativo.
- Pré-condições e massa de dados.
- Resultado esperado e resultado obtido.
- PASSOU / FALHOU / BLOQUEADO / NÃO EXECUTADO.
- Evidência (screenshot, trace, log sem dados pessoais, request/response redigidos).
- Passos mínimos para reproduzir e severidade.

Uma funcionalidade sem teste executado fica como **NÃO EXECUTADA**; não usar “aprovada por inspeção visual” como sinônimo de aprovação funcional.


### Compatibilidade com Docker Engine recente

O projeto inclui `backend/src/test/resources/docker-java.properties` com `api.version=1.44`. Essa configuração evita o fallback para a API 1.32 do cliente Docker embarcado no Testcontainers 1.x, que pode ser recusada por versões recentes do Docker Engine. A configuração é carregada no classpath dos testes.

Os testes de integração PostgreSQL não estão mais configurados para serem ignorados quando o Docker não está disponível. Se o socket não estiver acessível, `mvn test` deve falhar explicitamente em vez de apresentar os testes de integração como aprovados.
