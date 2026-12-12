# Cobertura frontend e conta SuperAdmin — ClinicCare v21

## SuperAdmin

A distribuição inclui `SUPER_ADMIN_EMAIL`, `SUPER_ADMIN_PASSWORD` e `SUPER_ADMIN_NAME` no `.env` e no `.env.example`. A API cria a conta com papel `SUPER_ADMIN` no primeiro início se o e-mail ainda não existir e a senha possuir ao menos 14 caracteres. O bootstrap normaliza o e-mail, aplica nome padrão se necessário, armazena a senha usando `PasswordEncoder` e não altera uma conta preexistente.

Credenciais de demonstração: consulte `CREDENCIAIS_DE_TESTE.txt`. O script `scripts/test-e2e-docker.sh` lê `.env` e fornece os valores ao Playwright para que o cenário do SuperAdmin não seja ignorado.

## Ampliação dos testes v21

- `src/auth/AuthContext.test.tsx`: ciclo de sessão e fluxos de autenticação.
- `src/api/client.test.ts`: normalização de erros HTTP/API.
- `src/auth/roleAccess.test.ts`: matriz de navegação, perfis, modo solo e recursos.
- Backend: `SuperAdminBootstrapTest` e `SecurityConfigCorsTest`.

## Meta de cobertura

A meta solicitada continua sendo >=97% para linhas, statements, funções e branches, considerando todos os arquivos de produção do frontend. Nenhum módulo ou página de produção foi excluído para inflar o resultado. A meta permanece pendente até a execução real de `npm run test:coverage`.

Nesta geração, a instalação das dependências não concluiu por indisponibilidade do `registry.npmjs.org` (`EAI_AGAIN`), e o ambiente não possui Docker ou Maven. Assim, não há novo relatório de cobertura nem resultado de execução a declarar. Execute `sudo bash scripts/test-frontend-docker.sh` no ambiente Docker local.
