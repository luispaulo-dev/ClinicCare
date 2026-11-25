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


## ClinicCare v14 — ajustes solicitados após validação da v13

### Ajustes implementados

- O indicador **Equipe ativa** agora conta somente colaboradores ativos e exclui `CLINIC_OWNER` e `PATIENT`. A API de equipe já mantém o proprietário fora da listagem operacional; as operações de atualização/status também foram limitadas aos papéis de colaborador.
- Ao criar um registro clínico vinculado a um agendamento, a API resolve a especialidade pelo agendamento e, quando necessário, pelo terapeuta associado. No formulário, o profissional responsável e sua área aparecem preenchidos e somente para leitura.
- A confirmação de assinatura apresenta a declaração de que o profissional confirma a realização/conclusão do atendimento. A API registra a declaração na resposta e vincula um identificador textual da declaração ao hash de integridade. A assinatura gov.br não está integrada nesta versão.
- O financeiro ganhou filtros adicionais de situação, categoria, colaborador e pesquisa por descrição/categoria/funcionário, além dos filtros de período, tipo de lançamento e regime CLT/PJ. Cada descrição continua abrindo o detalhe do lançamento.
- O cadastro CLT deixou de pedir uma quantidade manual de faltas. As faltas devem ser classificadas na Agenda como `NO_SHOW_NOTICE` (com aviso/justificada) ou `NO_SHOW` (sem aviso), e aparecem no histórico mensal do colaborador para auditoria. A folha mantém o salário mensal fixo CLT; não usa as sessões para recalcular esse salário.
- Prestadores PJ continuam com cálculo automático baseado nas horas das sessões e na política de faltas configurada na ficha.

### Massa de demonstração v14

A migration `V10__demo_multiclinicas_equipe_completa.sql` acrescenta uma segunda clínica e completa a primeira para disponibilizar dois proprietários no total e pelo menos dois colaboradores em cada categoria operacional (terapeuta, coordenação, recepção, apoio e administrador). Cada terapeuta de demonstração fica vinculado a pelo menos 15 pacientes fictícios.

Credenciais de demonstração (para as contas inseridas por seeds):

- Senha: `ClinicCare@2026`
- Clínica 1: `proprietaria@cliniccare.demo`
- Clínica 2: `andre.proprietario@cliniccare.demo`
- Funcionários: e-mails no padrão `papelN.clinicaN@cliniccare.demo` (ex.: `therapist1.clinica2@cliniccare.demo`).

### Validação desta entrega

- Revisão estática dos arquivos alterados e consistência estrutural do ZIP: realizada.
- Verificação TypeScript com `tsc`: não foi possível concluir, pois as dependências React/Vite não estavam instaladas e a instalação npm excedeu o tempo disponível.
- Build Spring Boot, execução do PostgreSQL/Flyway e testes de integração: não executados, pois Docker e Maven não estão disponíveis neste ambiente.
- A migration V10 deve ser confirmada na primeira inicialização local com `docker compose up -d --build`; os testes de runtime continuam pendentes.

## Correção pós-build — v14.1 (12/12/2026)

### Erro reportado no build do frontend

O build Docker interrompia em `frontend/src/pages/Pages.tsx`, componente `RecordsPage`, porque o formulário de novo registro clínico consultava `user` (ID, perfil e nome), mas o componente não obtinha esse valor do contexto de autenticação.

### Correção aplicada

- Adicionado `const {user}=useAuth();` no início de `RecordsPage`, usando o `useAuth` já importado e o tipo `User` já declarado no `AuthContext`.
- As referências existentes a `user?.id`, `user?.role` e `user.fullName` passam a estar no escopo correto. A escolha do especialista e da especialidade permanece com as mesmas regras; nenhuma regra de negócio foi alterada.

### Validação desta correção

- Inspeção do trecho: aprovada; `useAuth` é chamado incondicionalmente no início do componente e antes dos demais hooks.
- Transpilação sintática TSX: aprovada com o compilador TypeScript disponível neste ambiente.
- Build completo `npm run build`: não executado, pois `npm install --no-audit --no-fund` expirou neste ambiente e as dependências não ficaram disponíveis. Portanto, esta correção remove as referências fora de escopo apontadas no log, mas o build completo precisa ser confirmado pelo Docker local.


## Complementos da v14.2

- A API cria um identificador de inicialização novo a cada processo. Tokens de acesso emitidos por um processo anterior são recusados.
- No início da API, os refresh tokens antigos são revogados; nenhum dado de clínica é excluído.
- O frontend compara o identificador da API antes de restaurar uma sessão salva e retorna ao login quando detecta reinicialização.
- Requisições sem autenticação válida respondem HTTP 401, em vez de apresentar 403 genérico. Respostas 403 continuam reservadas a permissões insuficientes.
- Login e cadastro agora compartilham o tema claro/escuro salvo pelo sistema e oferecem o seletor de tema; a preferência é aplicada também após autenticar.
- A lista de credenciais fictícias e papéis foi adicionada em `docs/ACESSOS_DEMO_V14.md`.
