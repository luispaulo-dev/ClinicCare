# Revisão funcional v13

Esta revisão parte do pacote v12 e mantém as migrations Flyway existentes, os nomes dos serviços Docker Compose e os volumes persistentes.

## Correções aplicadas

1. **Agenda do administrador:** o perfil `CLINIC_ADMIN` já tinha acesso à página e à permissão `APPOINTMENTS_READ`, mas os endpoints de recursos/listagem, o dashboard e a verificação de acesso ao detalhe não o incluíam na visão geral. Agora o administrador consulta os horários de toda a clínica em modo somente leitura. A criação, edição, cancelamento e alteração de status continuam restritos aos perfis previstos.
2. **Imutabilidade de anexos em prontuário assinado:** a API agora bloqueia inclusão e exclusão de anexos depois da assinatura. A interface também oculta a ação de exclusão para registros assinados. Os anexos devem ser enviados antes da assinatura.
3. **Documentação:** README e matriz de módulos atualizados para descrever a agenda geral de proprietário, administrador e coordenação, com edição restrita a proprietário e recepção.
4. **Higiene de build:** arquivos `*.tsbuildinfo` passam a ser ignorados pelo Git.

## Itens anteriores conferidos no v12

- O dashboard só inclui valores financeiros quando o usuário possui `FINANCE_READ` e o plano habilita `financeiro`.
- A coordenação está incluída na consulta geral da agenda e no serviço de autorização de detalhes.
- A tela Equipe diferencia leitura de escrita: coordenação consulta, proprietário/administrador administram.
- A coordenação aparece no menu Financeiro, condicionado à funcionalidade do plano; a API mantém leitura sem escrita.
- O atalho **Nova evolução** usa `/platform/features`, sem depender de `/platform/subscription`.
- `.env.example` e README usam o mesmo e-mail padrão do pgAdmin.
- A V4 permanece com os tipos financeiros originais; a V9 realiza a conversão dos dados demonstrativos.

## Validação realizada nesta revisão

- Integridade do ZIP de entrada: aprovada (`unzip -t`).
- Revisão estática dos controllers, permissões, serviços, frontend, Docker Compose e migrations: realizada.
- Build frontend: não concluído neste ambiente porque a instalação das dependências npm excedeu o tempo disponível; a execução de `npm run build` sem `node_modules` produziu erros de resolução de módulos e não deve ser interpretada como erro de TypeScript do projeto.
- Build/testes backend e execução Docker: não executados neste ambiente, pois Maven e Docker não estão disponíveis.

Antes da apresentação, executar no ambiente local: `sudo docker compose up -d --build`, acompanhar `sudo docker compose logs --tail=100 api` e `sudo docker compose logs --tail=80 frontend`, e validar os perfis descritos em `docs/TESTES.md`.

## Complemento da auditoria técnica — 12/12/2026

### Ajustes de infraestrutura incluídos nesta revisão

- O container da API agora possui um healthcheck HTTP para `/actuator/health`, executado por uma classe Java mínima que usa apenas a biblioteca padrão. Assim, a imagem final não depende de `curl`/`wget`.
- O frontend agora aguarda a API ficar saudável, em vez de apenas aguardar o container da API iniciar.

### Verificações adicionais

- `unzip -t`: aprovado; nenhum erro de integridade no ZIP original.
- `docker-compose.yml`: analisado com parser YAML; sintaxe válida.
- Rotas-base dos controllers conferidas com os prefixos utilizados no frontend; os módulos principais usam o prefixo `/api` esperado pelo Nginx.
- `grep` por marcadores `TODO`, `FIXME`, `XXX` e `UnsupportedOperationException`: nenhum marcador encontrado no código examinado.
- Ambiente de análise: Java 21 e Node 22 disponíveis; Docker e Maven ausentes.
- `npm install --no-audit --no-fund --ignore-scripts`: não concluiu dentro do limite de execução. Consequentemente, o build TypeScript/Vite não pôde ser validado. A execução de `tsc` sem as dependências instaladas gera erros de resolução de módulos e não é evidência suficiente de defeitos no código.
- Não foi possível executar `mvn test`, `mvn package`, migrations PostgreSQL ou testes HTTP integrados neste ambiente.

### Pendências que exigem execução com Docker/PostgreSQL

1. Executar o build das imagens e confirmar a compilação do helper `Healthcheck.java` e do Spring Boot.
2. Confirmar que a API fica `healthy` e que o frontend inicia após ela.
3. Executar todas as migrations Flyway em um volume novo e confirmar `ddl-auto: validate`.
4. Executar os cenários de isolamento entre duas clínicas e os fluxos ponta a ponta descritos em `docs/TESTES.md`.
5. Gerar e versionar `package-lock.json` em ambiente com acesso ao registry npm para tornar a instalação do frontend reproduzível.

Este complemento não declara aprovados os testes de execução que não puderam ser realizados. As regras de negócio não foram alteradas sem uma reprodução executável do defeito.
