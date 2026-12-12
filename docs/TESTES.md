# Testes e validação — ClinicCare v21.6

Esta página é o índice da estratégia de qualidade do projeto. A versão do pacote é v21.6; não considere a suíte aprovada até que os comandos Docker abaixo sejam executados e os resultados registrados. A v21.6 inclui as migrations V19 e V20; o banco atualiza de 18 para 20 migrations.

## Documentos

- [`CORRECOES_V21_5.md`](CORRECOES_V21_5.md): correções operacionais e de fluxos realizadas após a auditoria da v21.4.

- [`PLANO_TESTES_AUTOMATIZADOS.md`](PLANO_TESTES_AUTOMATIZADOS.md): testes unitários, integração PostgreSQL/Testcontainers, frontend/Vitest, ponta a ponta/Playwright, comandos e critérios de aceite.
- [`ROADMAP_TESTES_MANUAIS.md`](ROADMAP_TESTES_MANUAIS.md): roteiro detalhado por papel e módulo, com IDs, passos, resultados esperados e limitações conhecidas.

## Suíte automatizada incluída

A v21.6 mantém e amplia os testes unitários de autenticação/sessão, conversão de erros HTTP, navegação por papel/recursos, bootstrap SuperAdmin e CORS. Consulte [`REVISAO_V21.md`](REVISAO_V21.md) para o inventário e o estado de execução desta versão.

### Backend

- JUnit 5 e Mockito.
- Testes do bootstrap SuperAdmin e da configuração CORS.
- Matriz de permissões por papel.
- Controle de vínculo paciente–clínica.
- Regra de transição de status e bloqueio por horário.
- Testcontainers PostgreSQL 16 + Spring Boot + MockMvc para migrations, login, convites, troca de contexto multi-clínica, RLS/escopo e permissões.

Comando pelo container Maven com acesso ao Testcontainers:

```bash
sudo bash scripts/test-backend-docker.sh
```

### Frontend

- Vitest + jsdom + React Testing Library para ciclo de sessão, login, cadastro pendente/ativo, logout offline, expiração de token e troca de clínica.
- Testes de `apiError` para mensagens de erro da API.
- Vitest para matriz de navegação por papel, modo solo e recursos do plano.
- Playwright/Chromium para login/navegação por perfil, troca de clínica no portal e convite de funcionário.

Comandos em containers descartáveis:

```bash
sudo bash scripts/test-frontend-docker.sh
sudo bash scripts/test-e2e-docker.sh
```

A API e o frontend devem estar ativos para Playwright. Para executar tudo em sequência, use `sudo bash scripts/start-and-test.sh`. Ver `PLANO_TESTES_AUTOMATIZADOS.md` para critérios de aceite.

## Limites da validação desta entrega

Os testes adicionados constituem uma base de automação, não prova matemática de pleno funcionamento nem cobertura de 100% de todas as regras. A classe Testcontainers não ignora ausência do Docker: a execução deve falhar explicitamente se o socket não estiver acessível. Confirme também que o relatório Surefire não apresenta testes ignorados. A suíte E2E atual cobre jornadas críticas de smoke, não todos os CRUDs de todas as páginas. O roadmap manual detalha o restante e deve ser executado no navegador.

O pacote deve ser considerado validado somente depois de executar os comandos de backend, frontend, build e E2E no ambiente em que a apresentação ocorrerá e registrar todos os casos aplicáveis do roadmap.


## Diagnóstico dos erros da primeira execução (v20.1)

A primeira execução reportou dois erros em `DashboardAndCoordinatorAccessTest`: os objetos `Appointment` usados como fixtures não tinham ID, embora a resposta do dashboard use `Map.of` e entidades persistidas possuam UUID. Os fixtures agora definem o ID com `ReflectionTestUtils`.

Os sete testes de integração foram ignorados porque o Testcontainers tentou usar Docker API 1.32, recusada pelo daemon local. Foi adicionado `backend/src/test/resources/docker-java.properties` com `api.version=1.44`, e a anotação deixou de ignorar ausência de Docker. O resultado esperado na próxima execução é: integração executada ou falha explícita de conectividade, nunca `Skipped: 7` silencioso.


## Resultado reportado pelo usuário na v20.1 e correção v20.2

Na execução de `scripts/test-backend-docker.sh` em Linux Mint 22.3 / Docker Engine 29.10.1, os testes unitários passaram (30 testes, zero falhas). A classe `PostgresApiIntegrationTest` falhou antes de executar seus cenários porque o runner Maven não conseguiu conectar ao Ryuk em `host.docker.internal:32768` (`SocketTimeoutException`). Isso é falha de conectividade do runner com o container auxiliar do Testcontainers, não falha de assertiva da aplicação.

Na v20.2, `scripts/test-backend-docker.sh` foi ajustado para executar o container Maven com `--network host` e `TESTCONTAINERS_HOST_OVERRIDE=127.0.0.1`, removendo o mapeamento `host.docker.internal`. O objetivo é permitir que o runner alcance as portas aleatórias publicadas pelo daemon Docker no host Linux. A alteração é uma correção de configuração; deve ser confirmada executando o script novamente. Ainda não há resultado de execução da v20.2.

## Correções v20.3 após execução local do Testcontainers

O usuário executou a v20.2 e confirmou que Ryuk e PostgreSQL 16.16 iniciaram e que as 18 migrations foram aplicadas. Os 30 testes unitários passaram. Quatro dos sete cenários de integração falharam: duas falhas revelaram defeitos reais (mapeamento de `ResponseStatusException` para 500 e uso de `Instant.plus(ChronoUnit.WEEKS)` na recorrência), e duas eram asserções/fixtures inadequadas (matcher de tipo concreto JSON e body inválido no teste de permissão financeira). A v20.3 corrige os quatro pontos e inclui verificação de recorrência semanal de sete dias. Execute `sudo bash scripts/test-backend-docker.sh` novamente; até haver novo log, o backend continua pendente de aprovação.


### Diagnóstico E2E de autenticação (v20.4)

O runner usa `http://localhost:5174` para coincidir com `FRONTEND_URL` no Compose. Se o login falhar, `frontend/e2e/helpers.ts` informa o status HTTP e o corpo devolvido por `/api/auth/login`, reduzindo falhas genéricas por timeout de navegação.


## Estado da v21.6

O usuário informou para a versão anterior que o frontend passou no build e em 36 testes, com cobertura global reportada de 17%, e que 18 migrations foram aplicadas no PostgreSQL 16. A v21.6 adiciona duas migrations e altera código Java/React; portanto, esses resultados não devem ser atribuídos a esta versão. Nesta geração, Docker/Maven/npm não estavam disponíveis ou não conseguiram resolver dependências e a execução completa da v21.6 permanece pendente.
