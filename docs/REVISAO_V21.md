# ClinicCare v21 — ampliação de testes e inicialização do SuperAdmin

## Alterações incluídas

### Frontend

- Vitest passa a executar em `jsdom` e usa `@testing-library/react` para testar o `AuthProvider`.
- Foram adicionados testes para recuperação de sessão com o mesmo identificador de instância, invalidação após reinicialização da API, sessão incompleta, indisponibilidade da API, login, cadastro pendente, cadastro ativo, logout offline, evento de expiração e troca de clínica do portal.
- `apiError` ganhou testes para os formatos `erro`, `detail`, `message`, texto simples, HTML inesperado, status HTTP, falha de conexão e erros JavaScript comuns.
- A matriz de navegação ganhou casos de visitante, papel desconhecido, recursos indisponíveis, modo autônomo, vínculo de prestador e menus de gestão.
- O escopo do relatório de cobertura continua incluindo os arquivos de aplicação, sem excluir páginas ou componentes de negócio para aumentar artificialmente o percentual.

### Backend

- O bootstrap do SuperAdmin foi reformatado e passou a normalizar o e-mail, aplicar nome padrão quando necessário e manter o comportamento de não sobrescrever uma conta preexistente.
- Testes unitários verificam criação da conta ativa, hash da senha, e-mail normalizado, ausência de associação a clínica, configurações incompletas, conta preexistente e nome padrão.
- Testes de CORS verificam origens locais e configurada, rejeição de origem não autorizada, métodos/cabeçalhos esperados e ausência de credenciais cross-origin.

### Operação e credenciais

- `docker-compose.yml` mantém o identificador da linha v20.4 e os nomes explícitos dos volumes para preservar a compatibilidade com dados locais já existentes.
- `.env.example` agora inclui as credenciais do SuperAdmin local, alinhadas ao arquivo `.env` distribuído e ao script E2E.
- O README contém o comando direto de inicialização e os três comandos de teste.

## Estado da validação nesta geração

Não foi possível executar os testes nesta estação de geração:

- `docker` não está instalado/disponível no ambiente.
- `npm install --no-audit --no-fund` não concluiu porque as tentativas de acesso ao `registry.npmjs.org` retornaram `EAI_AGAIN`.
- `mvn` não está instalado no ambiente.

Foram adicionados os testes e feitas validações estáticas de estrutura/arquivos, mas os novos testes não podem ser declarados aprovados antes de rodarem no ambiente com Docker. Execute:

```bash
sudo bash scripts/test-frontend-docker.sh
sudo bash scripts/test-backend-docker.sh
sudo bash scripts/test-e2e-docker.sh
```

## Meta de 97% de cobertura

A meta de 97% global permanece **não comprovada e não atingida nesta entrega**. A suíte foi ampliada nas áreas críticas indicadas, mas a medição V8 não pôde ser executada. O percentual só deve ser considerado alcançado quando o relatório `frontend/coverage/index.html` e a saída de `npm run test:coverage` confirmarem pelo menos 97% em linhas, statements, funções e branches, mantendo todo o código de produção no escopo.

## Segurança das credenciais

As credenciais SuperAdmin deste pacote são somente para demonstração local. Troque-as antes de expor a aplicação à rede. O bootstrap não redefine a senha nem o papel de uma conta com o mesmo e-mail já existente; alterar apenas `.env` depois que a conta foi criada não troca a senha armazenada.
