# ClinicCare v0.21.7 — Gestão de Clínicas SaaS (MVP)

Aplicação web multi-tenant para clínicas de Fisioterapia, Terapia Ocupacional, Psicologia e áreas afins. O repositório reúne frontend React/TypeScript, API Java/Spring Boot, PostgreSQL 16, migrations Flyway e ambiente local Docker Compose.

> **Status:** MVP público para avaliação técnica e demonstração local. Os módulos principais estão integrados e validados por testes automatizados (backend, frontend e E2E). Cobrança recorrente real, assinatura digital ICP-Brasil, WhatsApp oficial, TISS e NFS-e estão no roadmap da v1.0 (privada) e dependem de fornecedores e homologações externas.
>
> **Contas de demonstração:** as credenciais em `CREDENCIAIS_DE_TESTE.txt` são fictícias, existem apenas na massa demo local (`DEMO_SEED_ENABLED=true`, habilitada pelo script de demonstração) e não correspondem a nenhum domínio ou serviço real. Fora da demo, os defaults são seguros: seed desligado, simulação de pagamento desligada e Swagger desligado. Não use dados reais nesta versão.

## Tecnologias

- Backend: Java 21, Spring Boot 3.3.5, Spring Web, Validation, Data JPA, Security, JWT (JJWT), Springdoc/OpenAPI.
- Frontend: React 18, TypeScript, Vite, React Router, Axios e Lucide.
- Dados: PostgreSQL 16, Flyway, JSONB e Row Level Security (RLS).
- Infraestrutura: Docker Compose, Nginx e volumes persistentes (pgAdmin apenas no profile opcional `admin-tools`).

## Extrair e executar (pacote completo)

Pré-requisitos: Docker Engine e Docker Compose v2. O ZIP v21.7 contém o projeto completo (backend, frontend, banco e scripts): basta extrair e rodar o script abaixo, sem instalar Java/Node na máquina. Para uma instalação nova, extraia em uma pasta nova. Para atualizar uma instalação anterior preservando os dados, extraia em uma pasta nova e copie o `.env` privado da instalação antiga para a pasta v21.7 **antes** de iniciar. O projeto reutiliza nomes fixos dos volumes Docker; não gere credenciais novas contra um volume PostgreSQL já inicializado.

```bash
# Exemplo: extraia o ZIP para ClinicCare_v21_7 e entre nessa pasta.
cd ClinicCare
sudo bash scripts/start-demo.sh
```

Em instalação nova, `start-demo.sh` cria `.env` a partir de `.env.example`, gera senhas/chaves aleatórias com pelo menos 32 caracteres e habilita, somente nesta instalação local, os dados fictícios (`DEMO_SEED_ENABLED=true`, locations Flyway `classpath:db/migration,classpath:db/demo`) e a simulação de pagamento (`BILLING_SIMULATION=true`). Fora do script de demonstração, os defaults são seguros: seed desligado, simulação desligada, Flyway só com `classpath:db/migration` e Swagger desligado (`SPRINGDOC_ENABLED=false`). Se detectar um volume antigo e não encontrar `.env`, interrompe a execução e orienta copiar o arquivo privado da instalação anterior. Em atualização, o script preserva os segredos existentes, valida a configuração, constrói a aplicação e aguarda os healthchecks. A primeira referência da massa demo é salva em `backups/demo-baseline.dump`, sem sobrescrever uma referência já existente. O arquivo `.env` real não é distribuído no ZIP.

O serviço `tests` pertence ao perfil Compose `test` e o pgAdmin ao profile `admin-tools`; nenhum dos dois sobe com a aplicação normal. PostgreSQL, API e frontend publicam portas somente em `127.0.0.1`, e o Nginx não expõe Swagger/OpenAPI/Actuator. O Compose exige segredos no `.env`; não há senha padrão embutida para PostgreSQL, pgAdmin ou JWT. Ao reutilizar um volume PostgreSQL existente, preserve as credenciais do volume; mudar a senha no `.env` sem atualizá-la no banco impede a conexão.

Não é necessário executar `docker compose down` antes da atualização. Não use `docker compose down -v`, `docker volume prune` ou remova volumes para atualizar: essas operações podem apagar o banco, anexos e dados do pgAdmin.

```bash
sudo docker compose ps
sudo docker compose logs -f api
```

Acompanhe os serviços:

```bash
docker compose ps
docker compose logs -f api
```

Endereços locais:

| Serviço | Endereço |
|---|---|
| Aplicação web | http://localhost:5174 |
| API | http://localhost:8080/api |
| pgAdmin (opcional) | `docker compose --profile admin-tools up -d pgadmin`, depois http://localhost:5050 |
| Health da API | http://localhost:8080/actuator/health |

Swagger/OpenAPI ficam desligados por padrão (`SPRINGDOC_ENABLED=false`) e não são expostos pelo frontend. No pgAdmin opcional, crie uma conexão com host `db`, porta `5432`, banco `cliniccare` e usuário `cliniccare`. A senha é a definida em `POSTGRES_PASSWORD` no `.env`.

## Primeiro acesso

1. Abra a aplicação web e selecione **Criar conta gratuita**.
2. Escolha o modelo de uso: **Sou dono de uma clínica com equipe** ou **Sou profissional autônomo, sem equipe**. Para o modo autônomo, informe também sua especialidade e disponibilidade inicial.
3. A clínica ou espaço autônomo é criado com o plano **Clínica** em avaliação por 14 dias. A agenda e o prontuário são bloqueados pelo backend após o fim do trial até a contratação/reativação. No modo autônomo, o proprietário também pode ser o profissional responsável pela agenda.
4. No modo com equipe, convide os funcionários pela tela **Equipe**. O link determina a clínica e a função; o acesso do funcionário fica pendente até revisão e ativação pela clínica.
5. Cadastre pacientes e vincule-os aos profissionais em **Pacientes**. O formulário valida os limites dos campos e apresenta a mensagem devolvida pela API em caso de falha.
6. Crie agendamentos na **Agenda**, marque como Concluído após o atendimento e registre evoluções em **Prontuários**. A opção **Visualizar** abre o conteúdo integral do registro.
7. O profissional autônomo pode alterar sua especialidade e disponibilidade em **Meu perfil → Configuração do espaço autônomo**. Os módulos Financeiro, Relatórios e Portal do Paciente são liberados conforme o plano. A troca de plano e o pagamento funcionam em modo de simulação.

### Criar usuário SUPER_ADMIN opcional

O `scripts/start-demo.sh` habilita os dados e as contas fictícias apenas para esta instalação local e configura segredos aleatórios no `.env` (incluindo o SuperAdmin). Ela acessa `http://localhost:5174/admin` e não possui clínica associada. Consulte `CREDENCIAIS_DE_TESTE.txt`. O bootstrap nunca redefine senha, papel ou status de uma conta existente. Em ambientes fora da demonstração, mantenha `DEMO_SEED_ENABLED=false`, `BILLING_SIMULATION=false` e `SPRING_FLYWAY_LOCATIONS=classpath:db/migration` (defaults do Compose); o seed demo não é instalado. Não exponha as credenciais do arquivo `CREDENCIAIS_DE_TESTE.txt` em rede pública.

## Testes automatizados da v21.7

A inicialização normal não executa testes. O serviço `tests` só pode ser iniciado explicitamente pelo perfil `test`. Para subir a aplicação e, em uma segunda etapa, executar as suítes em sequência, use:

```bash
sudo bash scripts/start-and-test.sh
```

O script constrói a aplicação, aguarda os healthchecks e executa os testes frontend, backend e E2E em containers descartáveis. Ao final, os serviços continuam em execução. Também é possível rodar apenas a infraestrutura com `sudo bash scripts/start-demo.sh` e executar cada script de teste separadamente.

Se preferir executar etapas separadamente:

```bash
sudo docker compose up -d --build --wait --wait-timeout 240
sudo bash scripts/test-frontend-docker.sh
sudo bash scripts/test-backend-docker.sh
sudo bash scripts/test-e2e-docker.sh
```

Os scripts de teste preservam o banco persistente da aplicação. Os testes de backend usam PostgreSQL descartável via Testcontainers; não removem nem resetam o volume da clínica. O E2E do SuperAdmin usa `SUPER_ADMIN_EMAIL` e `SUPER_ADMIN_PASSWORD` do `.env`; o workflow CI injeta credenciais descartáveis e mantém `DEMO_SEED_ENABLED=true` apenas no ambiente de teste. A ausência de Docker/daemon impede a execução desses scripts.

Para executar pelo serviço Compose opcional, use `sudo HOST_PROJECT_DIR="$PWD" docker compose --profile test run --rm tests`. Não use `--profile test` na inicialização normal da demonstração.

## Planos comerciais da v21.7

| Plano | Mensal | Equivalente mensal no anual* | Profissionais |
|---|---:|---:|---:|
| Solo | R$ 79,00 | R$ 66,00 | 1 |
| Consultório | R$ 219,00 | R$ 183,00 | até 3 |
| Clínica | R$ 499,00 | R$ 416,00 | até 8 |
| Rede | R$ 999,00 | R$ 833,00 | até 20 |

Pacientes, recepção e usuários administrativos são ilimitados; excedente por profissional: Consultório +R$ 59, Clínica +R$ 49, Rede +R$ 39. O limite de contratação é aplicado à quantidade de profissionais. O trial dura 14 dias no plano Clínica. *Os preços anuais são equivalentes mensais de referência, não representam cobrança anual integrada: contratação, desconto de 30% para as dez primeiras clínicas e controle de quantidade de meses ainda não estão conectados a um gateway. A cobrança do MVP continua explicitamente simulada. Consulte `docs/PLANO_COMERCIAL_V21_7.md`.

## Segurança e limites conhecidos da v21.7

- Tokens de sessão ficam em `localStorage` neste MVP; migrar o refresh token para cookie `HttpOnly; Secure; SameSite` exige mudança no backend e está pendente para produção.
- O portal exige código de uso único emitido pela clínica, vinculado a um paciente específico, guardado como hash e expirando em 24 horas. Não há associação por e-mail nem diretório público de clínicas.
- Somente o profissional autor pode editar o rascunho e assinar; o ID do signatário é armazenado e a consulta/download/visualização de anexos gera eventos de auditoria. Isso é assinatura eletrônica simples, não ICP-Brasil.
- A migração V19 cria constraints de unicidade e sobreposição. Antes de aplicar em bancos com dados antigos, verifique duplicidades; a migration interrompe com mensagem específica se encontrar e-mails duplicados ou horários conflitantes.
- Login limita cinco falhas por janela de 15 minutos por IP e e-mail. O contador é em memória por instância; para múltiplas réplicas deve ser substituído por Redis/WAF.
- O cancelamento solicitado mantém acesso até o vencimento; depois do vencimento os módulos de agenda, prontuário, financeiro, relatórios e portal são bloqueados. O login continua liberado para que a clínica veja a assinatura.
- As contas fictícias continuam declaradas nas migrations históricas para não quebrar checksums de instalações existentes. Com `DEMO_SEED_ENABLED=false`, elas são desativadas e seus hashes são substituídos na inicialização da API.

## Estrutura

```text
ClinicCare/
├── backend/                 # API Spring Boot / Java 21
│   └── src/main/resources/db/migration
├── frontend/                # SPA React + TypeScript + Vite
├── initdb/                  # Papel PostgreSQL de runtime sem BYPASSRLS
├── docs/                    # Arquitetura, API, operação, segurança e testes
├── docker-compose.yml
└── .env.example
```

## Comandos úteis

```bash
# Ver estado e logs
docker compose ps
docker compose logs -f api frontend db

# Reiniciar API após alteração de configuração
docker compose restart api

# Recriar imagens após alteração de código
sudo docker compose up -d --build

# Parar mantendo os dados
docker compose down

# Restaurar somente o banco à massa inicial, mantendo um backup do estado atual
sudo bash scripts/reset-demo.sh

# Reset destrutivo de todos os volumes (apaga banco, anexos e pgAdmin; não recomendado)
# docker compose down -v
```

## Atualização v21.1 — correção do build e bateria orquestrada

- Corrigida a tipagem dos mocks Axios nos testes de AuthContext: os mocks são tipados individualmente com `vi.mocked(api.get)` e `vi.mocked(api.post)`, evitando que o TypeScript trate `mockResolvedValue`/`mockRejectedValue` como membros inexistentes durante `tsc -b`.
- Adicionado healthcheck HTTP ao frontend para permitir aguardar a aplicação pronta.
- Adicionado `scripts/start-and-test.sh`, que sobe a aplicação, aguarda os healthchecks e executa frontend, backend e E2E em sequência, mantendo os serviços ativos ao final.
- Testes unitários adicionais para restauração de sessão, login, cadastro pendente/ativo, logout offline, expiração de token e troca de clínica no portal.
- Testes da conversão de erros HTTP para mensagens compreensíveis e da matriz de navegação por perfil/recursos.
- Testes unitários do bootstrap SuperAdmin e da política CORS.
- O ZIP não distribui `.env`; `scripts/start-demo.sh` o cria localmente a partir de `.env.example`. O bootstrap SuperAdmin cria a conta somente se ela não existir e não redefine credenciais de contas existentes.
- A meta de cobertura global de 97% permanece pendente até que `npm run test:coverage` gere relatório comprovando os quatro indicadores. Não foram removidas páginas do escopo de cobertura.

## Atualização v20.3 — correções após a primeira execução de integração

A execução local da v20.2 iniciou Ryuk, PostgreSQL 16.16 e aplicou as 18 migrations. Os 30 testes unitários passaram; quatro de sete cenários de integração revelaram dois defeitos reais corrigidos nesta versão (status HTTP de erros de autenticação e recorrência semanal de agendamentos) e duas asserções de teste inadequadas. Consulte `docs/CORRECOES_V20_3.md`. Execute `sudo bash scripts/test-backend-docker.sh` para confirmar a suíte após as correções.

## Documentação adicional

- `docs/ARQUITETURA.md` — visão técnica e multi-tenancy.
- `docs/MODULOS.md` — cobertura funcional e limites atuais.
- `docs/API.md` — principais rotas REST e perfis.
- `docs/SEGURANCA_LGPD.md` — autenticação, RLS, auditoria e privacidade.
- `docs/OPERACAO.md` — configuração, backup, restore e troubleshooting.
- `docs/TESTES.md` — índice da estratégia de testes.
- `docs/PLANO_TESTES_AUTOMATIZADOS.md` — comandos e desenho dos testes unitários, integração PostgreSQL/Testcontainers, Vitest e Playwright.
- `docs/ROADMAP_TESTES_MANUAIS.md` — roteiro passo a passo por perfil (proprietário, autônomo, administrador, coordenação, terapeuta, recepção, apoio, paciente e SuperAdmin), incluindo testes negativos, segurança e limitações conhecidas.
- `docs/REVISAO_V20.md` — resumo desta revisão, suíte incluída e correção v20.2 para conectividade do Testcontainers.
- `docs/CORRECOES_V20_3.md` — correção dos erros de API/recorrência e das asserções de integração revelados pela execução PostgreSQL da v20.2.
- `docs/TESTES.md` — resultados reportados pelo usuário e estado das correções da suíte.

## Aviso de dados

O sistema pode armazenar dados pessoais e dados de saúde. Use dados fictícios enquanto realiza testes. Antes de qualquer utilização clínica real, implemente e valide controles adicionais de segurança, privacidade, continuidade, respaldo jurídico e conformidade aplicável.

## Credenciais de teste

A relação de usuários de demonstração e suas credenciais locais está em [`CREDENCIAIS_DE_TESTE.txt`](CREDENCIAIS_DE_TESTE.txt). As migrations históricas V4–V18 ainda contêm os registros de demonstração para preservar o checksum Flyway de bancos já instalados. Fora do modo local, `DemoAccountGuard` desativa as contas `@cliniccare.demo` e `@teste.demo`, troca seus hashes por valores aleatórios inacessíveis e força troca de senha. O modo normal de distribuição/produção deve manter `DEMO_SEED_ENABLED=false`.

## Ambiente de demonstração (dados fictícios)

Na inicialização de uma base nova, as migrações históricas Flyway `V4__dados_demo.sql` e `V5__remuneracao_e_folha.sql` criam uma clínica de demonstração, equipe, pacientes, agenda, exemplo de prontuário, lançamentos financeiros e valores de remuneração fictícios para demonstrar a folha. A migração é idempotente e não apaga dados existentes. As contas seed históricas usam a senha local `ClinicCare@2026`; essas credenciais são exclusivas da demo isolada e são desativadas pelo `DemoAccountGuard` quando `DEMO_SEED_ENABLED=false`.

| Perfil | E-mail | Senha |
|---|---|---|
| Proprietária da clínica | `proprietaria@cliniccare.demo` | `ClinicCare@2026` |
| Fisioterapeuta | `terapeuta@cliniccare.demo` | `ClinicCare@2026` |
| Recepção | `recepcao@cliniccare.demo` | `ClinicCare@2026` |
| Paciente (portal) | `joao.paciente@cliniccare.demo` | `ClinicCare@2026` |

Use somente para desenvolvimento local. Os cadastros são inteiramente fictícios. A conta de paciente possui acesso de portal; os demais perfis permitem testar os fluxos internos conforme as permissões implementadas.

O pgAdmin exige autenticação com `PGADMIN_EMAIL` e `PGADMIN_PASSWORD` do `.env`. O script gera uma senha aleatória forte; consulte o arquivo `.env` local para entrar. O serviço, o PostgreSQL, a API e o frontend são vinculados a `127.0.0.1`, não a todas as interfaces de rede. Ao registrar o servidor no pgAdmin, informe host `db`, porta `5432`, banco `cliniccare`, usuário `cliniccare` e a senha `POSTGRES_PASSWORD` do `.env`.


## Atualizações funcionais incluídas nesta revisão

- Cadastro de pacientes com validações de tamanho conforme o banco e mensagens de erro de API mais específicas.
- Tela Equipe com busca, filtro por situação, edição de colaboradores e configuração de remuneração.
- Tema escuro/claro com preferência salva no navegador; a marca ClinicCare retorna à Visão geral.
- Prontuário com ação de visualização integral do conteúdo do registro e atualização da lista.
- Folha de pagamento mensal em Relatórios: CLT = salário fixo mensal; prestador = horas consideradas conforme a regra individual de faltas × valor da hora. Exportação CSV disponível.

**Limite da folha:** trata-se de um cálculo administrativo do valor-base. Não calcula encargos, impostos, benefícios, descontos, férias, 13º salário ou regras trabalhistas/convencionais. A apuração final considera os status e a regra de pagamento descritos na seção de atualização mais recente; atividades não registradas na agenda não entram no cálculo.


**Critério adicional da folha:** somente colaboradores ativos entram na apuração do mês. Profissionais inativos ficam fora do total; reative ou ajuste o cadastro antes de voltar a incluí-los.

### Correção de cadastro de pacientes (revisão v3)

O registro do consentimento LGPD utiliza `OffsetDateTime` em UTC para as colunas PostgreSQL `TIMESTAMPTZ`. Isso evita o erro do driver PostgreSQL ao tentar inferir o tipo SQL de `java.time.Instant` em parâmetros do `JdbcTemplate`.


## Atualização v6 — faltas e folha de pagamento

A migração Flyway `V6__faltas_e_regras_de_pagamento.sql` adiciona a regra de pagamento individual de cada colaborador. Ela é aplicada automaticamente quando a API sobe; não remova volumes e não use `docker compose down -v` para atualizar.

Na Agenda, classifique uma ausência como `Falta justificada (com aviso prévio)` (`NO_SHOW_NOTICE`) ou `Falta injustificada (sem aviso)` (`NO_SHOW`). Para fins desta versão, a presença de aviso prévio é o critério que distingue as duas classificações. A folha mensal usa estas regras para prestadores:

- **Pagamento integral:** considera sessões realizadas, ainda agendadas/confirmadas/em andamento e os dois tipos de falta. Sessões canceladas ficam fora.
- **Integral sem faltas:** considera sessões realizadas e ainda agendadas; desconta faltas justificadas e injustificadas.
- **Integral sem faltas justificadas:** considera sessões realizadas e ainda agendadas, além de faltas injustificadas (sem aviso); desconta somente faltas justificadas (com aviso prévio).
- Para fins deste MVP, falta com aviso prévio é classificada como justificada; falta sem aviso é classificada como injustificada. Essa classificação pode ser refinada em uma versão futura com motivo/análise da justificativa.

O valor do prestador é calculado por horas consideradas × valor da hora. Sessões ainda agendadas aparecem separadamente na memória de cálculo e permanecem como previsão até serem concluídas, canceladas ou classificadas como falta. CLT continua com salário mensal fixo nesta versão; a classificação de faltas é exibida para conferência, mas não altera automaticamente o salário CLT. A folha não inclui encargos, impostos, benefícios, descontos legais ou convenções coletivas.

O atalho **Nova evolução** abre diretamente o formulário e solicita a escolha do paciente quando não há paciente/atendimento previamente selecionado. A tela **Cadastros e estrutura** é operacional: permite criar, editar e desativar unidades, centros de custo e cadastros de apoio. Especialidades, setores e salas são registros de referência e ainda não alimentam automaticamente todos os campos da Agenda/Equipe; configurações avançadas são armazenadas, mas não automatizam questionários, disponibilidade ou mensagens.


## Atualização v7 — tema, catálogos e critério de faltas

A migração Flyway `V7__sincronizar_catalogos_e_ajustar_folha.sql` importa para a tela de Cadastros e estrutura os setores e as especialidades já cadastrados nas tabelas legadas. Os dados de origem não são apagados.

O editor de conteúdo clínico usa as cores do tema ativo: superfície e texto claros no tema claro, superfície e texto escuros/claros respectivamente no tema escuro.

A regra `Integral sem faltas justificadas` desconta as horas de faltas justificadas (com aviso prévio) e remunera as faltas injustificadas (sem aviso). Valores antigos configurados como `WITHOUT_UNJUSTIFIED_ABSENCES` são migrados para `WITHOUT_JUSTIFIED_ABSENCES`, conforme a regra solicitada.

Nota histórica da revisão v7: naquele momento a conta era vinculada a um único tenant. A partir da v17, o Portal do Paciente permite uma conta global com vínculos independentes a várias clínicas; consulte a seção **Atualização v17 — portal multiclinica e convites de equipe** abaixo.


## Atualização v8 — agenda por perfil, faltas CLT e filtros financeiros

A migração Flyway `V8__agenda_clt_e_vinculo_financeiro.sql` adiciona os campos de jornada semanal e faltas mensais para colaboradores CLT, além do vínculo opcional de uma despesa com o colaborador correspondente. A migração é aplicada automaticamente na inicialização da API e não apaga dados existentes.

- **Proprietário, administrador e coordenação:** consultam o quadro geral da Agenda, com visão dos atendimentos da clínica no dia e seleção de outros períodos. Administrador e coordenação ficam em modo somente leitura. **Recepção e proprietário** também podem criar, editar ou cancelar agendamentos. A regra é protegida no backend, não apenas pela interface.
- **Profissionais:** entram em “Minha agenda”, veem somente os horários atribuídos ao próprio usuário, podem consultar outros períodos e, ao abrir um atendimento, seguem para o prontuário do paciente naquele contexto. Podem iniciar, concluir ou registrar cancelamento pelo profissional, mas não agendar pacientes.
- **Visão diária:** o painel e as listagens de agenda exibem horário e nome do paciente, mantendo ordenação cronológica.
- **Status de atendimento:** `SCHEDULED`, `CONFIRMED`, `IN_PROGRESS`, `COMPLETED`, `NO_SHOW_NOTICE` (avisou que faltará), `NO_SHOW` (não compareceu sem aviso), `CANCELED` (cancelado pela recepção) e `CANCELED_BY_PROFESSIONAL` (cancelado pelo profissional). As listagens de agenda são ordenadas por horário.
- **Colaboradores CLT:** o cadastro e a ficha incluem quantidade de faltas no mês, dias da semana e horário de entrada/saída. Esses dados são informativos nesta versão; o salário CLT permanece fixo, e a contagem manual de faltas não calcula desconto automático.
- **Financeiro:** filtros por período, tipo de lançamento (gastos/despesas ou recebíveis/receitas) e regime do colaborador (CLT ou prestador). Para filtrar por regime, a despesa precisa estar vinculada a um colaborador no campo “Funcionário vinculado”. Despesas sem esse vínculo aparecem quando “Todos” estiver selecionado.

Na folha de prestadores, “Integral sem faltas justificadas” remunera as faltas injustificadas e desconta as justificadas. O critério adotado nesta versão é aviso prévio (`NO_SHOW_NOTICE`) = justificada; sem aviso (`NO_SHOW`) = injustificada. Cancelamentos pela recepção ou pelo profissional não entram nas horas consideradas. Sessões agendadas/confirmadas/em andamento continuam como previsão até serem concluídas, canceladas ou classificadas como falta.

## Correção v8.1 — tipos do frontend

Esta correção resolve incompatibilidades TypeScript que impediam `npm run build` no frontend:

- `Appointment.patientName` é opcional no tipo usado em `DetailPages.tsx`, pois o nome é enriquecido na interface a partir da lista de pacientes; a API de agendamentos retorna o identificador do paciente, não esse campo calculado.
- `ClinicalRecord.appointmentId` é opcional no tipo compartilhado por `Pages.tsx`, pois a API de prontuários retorna o vínculo com o atendimento quando existe.

Não há alteração de banco, migração Flyway ou mudança nos dados persistidos nesta correção.

## Correções de revisão (V9)

A atualização inclui a migração `V9__corrigir_tipos_financeiros_demo.sql`, que normaliza lançamentos demonstrativos antigos (`RECEIVABLE`/`PAYABLE`) para os tipos usados pelo sistema (`INCOME`/`EXPENSE`). A migração suspende temporariamente `FORCE ROW LEVEL SECURITY` somente nessa tabela durante o `UPDATE` e restaura a proteção ao final.

Também foram corrigidos: sala vazia normalizada para `NULL` nos agendamentos; proxy `/api` do Vite para execução local; validação de atualização dos dados da clínica; período inicial do Financeiro até o último dia do mês; sincronização de filtros/abas com query string; atalhos do Dashboard condicionados ao perfil e ao recurso de prontuário do plano; validação de campos obrigatórios nos pedidos do portal e vínculos de profissionais; diretório de uploads local com fallback `./uploads` (o Compose mantém `/app/uploads`); e remoção do parâmetro não utilizado no hook `useLoad`.


## Dados de demonstração v14

A partir da migration V10, a massa histórica do ambiente local cria duas clínicas fictícias, dois proprietários, colaboradores por categoria e ao menos 15 pacientes por terapeuta. As contas seed usam a senha local documentada em `CREDENCIAIS_DE_TESTE.txt`; não habilite seeds em ambientes expostos. Consulte `docs/REVISAO_V14.md` para os logins dos proprietários e detalhes da massa de dados.

As faltas CLT/PJ são classificadas na Agenda: `NO_SHOW_NOTICE` para falta com aviso/justificada e `NO_SHOW` para falta sem aviso. A folha CLT mantém o salário mensal fixo; a remuneração PJ é calculada automaticamente conforme as horas e a política de faltas configurada.

## Atualizações v15

Consulte `docs/ALTERACOES_V15.md` para os detalhes de anexos em pré-visualização, exclusão antes da assinatura, perfil/foto, remuneração mensal PJ administrativa, relatórios por intervalo e massa de demonstração criada pela migration Flyway V11.


## Atualização v17 — portal multiclinica e convites de equipe

A v17 permite que uma conta de paciente tenha vínculos com várias clínicas. No cabeçalho do Portal, o seletor **Clínica ativa** alterna o contexto; próximos atendimentos, histórico, documentos, pagamentos e novos pedidos de agendamento são carregados apenas para a clínica selecionada. Para associar outra clínica, o paciente solicita à recepção, que confirma o cadastro e aprova o vínculo — não há auto-vínculo pelo portal. Prontuários e documentos não são copiados entre clínicas.

O cadastro público de funcionários passa a exigir um link de convite gerado na tela Equipe. Proprietário/Administrador escolhe a função e copia um link de uso único, válido por 7 dias, associado à clínica atual. O funcionário não escolhe outro tenant; seu acesso permanece pendente até revisão e ativação.

Consulte `docs/REVISAO_V17.md` para arquitetura, migrações V14/V15, endpoints e limites de segurança do MVP. As migrações são automáticas e não exigem apagar volumes.

### Teste rápido do portal multiclinica (v17)

A migration Flyway `V16__demo_paciente_multiclinica.sql` vincula a conta `joao.paciente@cliniccare.demo` às clínicas **Clínica Modelo** e **Clínica Horizonte** e cria dois atendimentos fictícios (um passado e um futuro) e dois lançamentos financeiros locais na segunda clínica. Entre no portal usando as credenciais locais listadas em `CREDENCIAIS_DE_TESTE.txt` e use o seletor **Clínica ativa** no cabeçalho para alternar entre elas. Cada clínica possui um cadastro local independente; prontuários, agenda, documentos e pagamentos não são copiados entre vínculos. Para associar outra clínica, solicite à recepção que confirme seu cadastro e aprove o vínculo.

A associação de um paciente a uma clínica adicional agora exige ação da equipe da clínica de destino pelo fluxo de liberação do portal em Pacientes. O vínculo iniciado pelo próprio paciente foi bloqueado porque a correspondência de e-mail, sem verificação independente ou aprovação, não comprova identidade.

## Modo Autônomo sem equipe (v18)

No cadastro público, o profissional que trabalha sozinho pode selecionar **Sou profissional autônomo, sem equipe**. O sistema cria um espaço com `operating_mode = SOLO` e utiliza a conta do proprietário como único profissional responsável pela agenda, sem criar funcionários fictícios ou exigir convites.

Durante o cadastro, o profissional informa especialidade/área de atuação, dias da semana e horário de atendimento. Depois, esses dados podem ser alterados em **Meu perfil → Configuração do espaço autônomo**. O proprietário aparece como profissional na agenda administrativa e no calendário público de solicitações do paciente. A gestão de equipe e convites não fica disponível nesse modo.

Clínicas existentes permanecem no modo `TEAM`, definido como padrão pela migration `V17__modo_autonomo_sem_equipe.sql`. Consulte `docs/REVISAO_V18.md` para detalhes e roteiro de validação.


## Demonstração do modo autônomo (v19)

A migration Flyway `V18__demo_autonomos_com_agenda.sql` acrescenta dois consultórios no modo `SOLO`, sem funcionários: Espaço Movimento (Ana Ribeiro) e Consultório Vida Ativa (Marcos Lima). Cada conta possui 15 pacientes fictícios e sete atendimentos por dia útil de segunda a sábado, com 30 dias de histórico e 60 dias de agenda futura. As sessões anteriores ao dia atual são marcadas como concluídas e geram receitas demonstrativas; as sessões de hoje e futuras permanecem agendadas. As credenciais estão em `CREDENCIAIS_DE_TESTE.txt`.

### Correção do link de convite de funcionários (v19)

Quando um proprietário abria o convite no mesmo navegador em que já estava conectado, a tela de cadastro redirecionava automaticamente para o painel da conta atual. Agora a página detecta o parâmetro `?convite=...` e apresenta uma etapa explícita: mostra a clínica/função do convite e oferece **Sair e continuar com o convite**. Após encerrar a sessão atual, o formulário de funcionário é exibido, mantendo o convite, sem cadastrar o proprietário como funcionário.


## Correção E2E v20.4

A execução Playwright usa `http://localhost:5174`, alinhado ao `FRONTEND_URL` padrão do Compose. A origem CORS é exatamente a configurada em `FRONTEND_URL` (padrão `http://localhost:5174`). Os cenários compartilham `frontend/e2e/helpers.ts`, que verifica a resposta HTTP do login e exibe apenas o status em caso de falha (o corpo pode conter tokens e nunca é impresso).

### Ajustes dos testes E2E da v20.4

Consulte `docs/CORRECOES_E2E_V20_4.md` para os ajustes nos seletores de alternância de clínica do paciente e validação do menu lateral por perfil. As alterações não modificam o comportamento funcional da aplicação.

## v21 — ampliação de testes e bootstrap SuperAdmin

A v21 ampliou a automação no ciclo de autenticação frontend, tratamento de falhas da API, permissões de navegação, criação do SuperAdmin e política CORS. A v21.5 estabilizou a inicialização e a restauração da demonstração. A v21.6 acrescenta os fluxos de código de acesso do portal, autoria/assinatura clínica, integridade de agenda, controle de trial e planos comerciais descritos em `docs/CORRECOES_V21_6.md`. A meta de cobertura global >=97% permanece pendente até a geração de relatório V8 real; nesta geração não foi possível resolver as dependências do frontend porque o registro npm não respondeu.

## Reset controlado da massa de demonstração com backup automático

`sudo bash scripts/reset-demo.sh` substitui o banco de dados pela referência criada no primeiro uso de `scripts/start-demo.sh`. Antes, gera um backup do estado atual em `backups/`. O comando exige a confirmação digitada `RESTAURAR`. O procedimento restaura somente o PostgreSQL; não apaga anexos do volume `cliniccare_uploads` nem o conteúdo do pgAdmin. Consulte `docs/DEMO_RESET.md` para limites e operação.

## Perfil de testes Compose

O serviço `tests` possui o perfil `test`; portanto `docker compose up` não o inicia. Para a bateria automatizada, use `sudo bash scripts/start-and-test.sh` ou, diretamente, `sudo HOST_PROJECT_DIR="$PWD" docker compose --profile test run --rm tests`. Detalhes em `docs/AUTOMACAO_TESTES_COMPOSE.md`.
