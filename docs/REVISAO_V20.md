# Revisão v20 — suíte de testes e roadmap funcional

## Objetivo

Acrescentar uma base de testes automatizados e um roteiro manual amplo para que cada papel do ClinicCare possa ser validado como usuário real.

## Alterações

### Backend

- Extraída a regra de mudança de status de atendimento para `AppointmentStatusPolicy`, reutilizada pelo `AppointmentController`.
- Adicionados testes unitários para bloqueio de conclusão/início/falta antes do horário, limite exato do início, perfis autorizados e estados finais imutáveis.
- Adicionada matriz explícita de permissões de todos os papéis no `RolePermissionMatrixCoverageTest`.
- Adicionado `PostgresApiIntegrationTest` com Testcontainers PostgreSQL 16, Spring Boot, MockMvc e migrations Flyway.
- Adicionadas dependências Testcontainers e relatório JaCoCo.

### Frontend

- Extraída regra de navegação por perfil/tenant solo/feature de plano para `getVisibleNavigation`, reutilizada pelo `AppLayout`.
- Adicionados testes Vitest para proprietário TEAM/SOLO, administrador, coordenação, terapeuta CLT/PJ, recepção, apoio, paciente, SuperAdmin e feature gating.
- Adicionado Playwright com quatro specs: navegação por perfis, portal multi-clínica, convite com sessão já autenticada e política integrada de criação/conflito/horário de atendimento.
- Adicionado relatório de cobertura Vitest.

### Documentação e CI

- Criado `docs/PLANO_TESTES_AUTOMATIZADOS.md` com camadas, comandos, critérios de aceite e lacunas de automação.
- Criado `docs/ROADMAP_TESTES_MANUAIS.md` com 265 casos identificados por código e resultados esperados.
- Atualizado `docs/TESTES.md`, `docs/MODULOS.md` e README.
- Criado `.github/workflows/quality.yml` para Maven/Testcontainers, Vitest/build e Playwright em CI.

## Papéis cobertos no roadmap

- Visitante/cadastro público e fluxo de convite.
- Proprietário de clínica com equipe.
- Proprietário autônomo sem equipe.
- Administrador da clínica.
- Coordenador.
- Terapeuta CLT.
- Terapeuta PJ.
- Recepcionista.
- Apoio (STAFF).
- Paciente com uma ou várias clínicas.
- SuperAdmin.

## Resultado das verificações disponíveis nesta geração

- 22 arquivos TypeScript/TSX analisados pelo parser TypeScript: zero erros sintáticos.
- `package.json`: JSON válido.
- `backend/pom.xml`: XML válido.
- `docker-compose.yml` e `.github/workflows/quality.yml`: YAML válido.
- Suíte: 6 classes JUnit unitárias, 1 classe de integração Testcontainers, 1 arquivo Vitest e 4 specs Playwright.
- Roteiro: 265 casos manuais identificados.

## O que não foi executado aqui

- `mvn test`/`mvn package`: Maven não está instalado neste ambiente.
- Testcontainers/PostgreSQL real: Docker não está instalado neste ambiente.
- `npm test`, `npm run test:coverage` e `npm run build`: dependências npm não estavam instaladas; `npm install` excedeu o limite de execução disponível.
- Playwright: requer frontend/API em execução e browser instalado; não foi executado aqui.

A análise sintática TypeScript não é typecheck nem build. Os testes adicionados precisam ser executados no host do projeto. A suite é uma base de regressão e não deve ser descrita como cobertura funcional de 100% até que todos os resultados sejam executados e registrados.


## Correções v20.1 após a primeira execução local

- Corrigidos os fixtures de duas verificações de dashboard para simular IDs UUID gerados pelo JPA. Os erros vinham de instâncias transitórias de `Appointment` nos testes, sem ID, passadas ao `Map.of` da resposta.
- Adicionado `src/test/resources/docker-java.properties` com `api.version=1.44` para compatibilidade do Testcontainers 1.x com Docker Engine que rejeita API 1.32.
- Removido `disabledWithoutDocker=true` do teste de integração: falta de Docker/socket agora falha explicitamente, sem marcar sete testes como ignorados.
- A suíte deve ser reexecutada localmente; estas mudanças não constituem resultado de execução aprovada.


## Evidência de execução local enviada pelo usuário (v20 original)

- `docker compose up -d --build --force-recreate`: BUILD FINISHED; imagem frontend executou `npm run build` com sucesso e imagens API/frontend foram criadas; DB e API ficaram healthy.
- `mvn test`: 37 testes descobertos, 28 passaram, 2 erros e 7 testes de integração ignorados.
- Os dois erros foram `NullPointerException` em `DashboardController` durante os testes de coordenação e administrador, porque os fixtures de `Appointment` não tinham UUID persistido.
- Os sete testes Testcontainers foram ignorados após o cliente Docker API 1.32 ser rejeitado pelo daemon (mínimo informado: 1.40).
- A v20.1 corrige os fixtures e configura API Docker 1.44 para Testcontainers; agora ausência de Docker causa falha explícita, não skip silencioso.
- Testes Vitest, cobertura frontend e Playwright ainda não foram executados pelo usuário.


## Correção v20.2 — rede do runner Testcontainers

A execução reportada da v20.1 passou em 30 testes unitários, mas falhou na inicialização da classe Testcontainers por timeout ao conectar ao Ryuk (`host.docker.internal:32768`). O script `scripts/test-backend-docker.sh` agora usa `--network host` e `TESTCONTAINERS_HOST_OVERRIDE=127.0.0.1`, para o runner Maven alcançar pelo loopback do Linux as portas publicadas pelo Docker Engine. O teste de integração continua obrigatório e não é desabilitado.

A correção não foi executada neste ambiente, pois ele não possui Docker Engine. O status permanece **aguardando confirmação local**.

## Correção v20.3 — falhas reveladas pela primeira integração PostgreSQL real

A execução local da v20.2 confirmou que a rede do Testcontainers foi corrigida: Ryuk iniciou, PostgreSQL 16.16 subiu e as 18 migrations Flyway foram validadas e aplicadas. A suíte descobriu quatro falhas em sete cenários de integração (30 testes unitários passaram):

1. **Defeito de API corrigido — autenticação inválida:** `AuthService` lança `ResponseStatusException(401)`, mas o `ApiExceptionHandler` capturava a exceção pelo handler genérico e respondia 500. Foi adicionado handler específico que preserva o status HTTP e a mensagem controlada.
2. **Defeito de API corrigido — recorrência de agendamentos:** `Instant.plus(i, ChronoUnit.WEEKS)` não é suportado por `Instant` e provocava `UnsupportedTemporalTypeException` ao criar agendamentos recorrentes. Agora o deslocamento semanal é calculado com `Duration.ofDays(7L * i)`. O teste de integração solicita duas ocorrências e verifica o intervalo exato de sete dias.
3. **Teste corrigido — portal multi-clínica:** o corpo JSON é uma lista válida, mas o matcher exigia especificamente uma implementação interna `ArrayNode`. O teste agora verifica quantidade mínima de itens, sem acoplar à classe concreta do parser.
4. **Teste corrigido — permissão financeira:** o cenário enviava `{}` e era rejeitado pela validação do DTO com 400 antes de alcançar a autorização por método. O teste agora envia um lançamento válido e então verifica o 403 para Coordenação.

### Evidência de execução v20.2 enviada pelo usuário

- Testes unitários: 30 passaram, zero falhas.
- Testcontainers: Ryuk conectou corretamente e PostgreSQL 16.16 iniciou.
- Flyway: 18 migrations validadas e aplicadas com sucesso no banco descartável.
- Integração: 7 cenários executados, 3 passaram e 4 falharam pelas causas listadas acima.
- A v20.3 corrige os dois defeitos de produção e os dois falsos negativos/asserções incorretas dos testes. A nova suíte ainda precisa ser executada localmente; não declarar `BUILD SUCCESS` antes dessa execução.


## Complemento v20.4 — diagnóstico de login E2E

A primeira execução E2E na v20.3 falhou em todos os fluxos autenticados, mantendo o navegador em `/login`. A configuração do runner usava `http://127.0.0.1:5174`, enquanto o CORS local aceitava `FRONTEND_URL` (padrão `http://localhost:5174`) e `http://localhost:5174`. Isso podia rejeitar o cabeçalho Origin encaminhado pelo Nginx antes do processamento de login.

Correções: o runner agora usa `http://localhost:5174`; a API aceita também `http://127.0.0.1:5174`; e os testes compartilham um helper que valida a resposta POST `/api/auth/login`, incluindo status e corpo de resposta no diagnóstico. A suíte E2E deve ser executada novamente na v20.4.
