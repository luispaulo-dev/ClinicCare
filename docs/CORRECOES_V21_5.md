# Correções v21.5 — estabilização da demonstração

## Inicialização e testes

- O serviço Compose `tests` agora pertence ao perfil `test`; `docker compose up` normal não o inicia.
- O orquestrador `scripts/start-and-test.sh` sobe a aplicação e executa as suítes diretamente, em sequência, sem disparar outro runner pelo Compose.
- O workflow de CI passa credenciais específicas de SuperAdmin ao bootstrap da API e ao Playwright, para que o cenário não seja ignorado.

## Dados e operação

- Removido o `.env` real do pacote; permanece apenas `.env.example`. `scripts/start-demo.sh` gera o `.env` local na primeira execução.
- Adicionada referência local da massa inicial e reset com backup automático do estado atual (`scripts/reset-demo.sh`). O reset substitui o PostgreSQL, preserva o dump anterior e não remove uploads nem pgAdmin.
- O teste E2E de convite revoga o convite criado mesmo quando as verificações falham.

## Portal e consentimento

- Vínculos com clínicas adicionais agora precisam ser criados pela equipe da clínica de destino. A autoassociação de paciente por simples correspondência de e-mail foi bloqueada e a interface informa o procedimento seguro.
- O cadastro público de paciente exige aceite explícito da Política de Privacidade e do tratamento de dados necessários; o backend não grava mais consentimento automaticamente sem a confirmação recebida.
- O cadastro público também consulta o limite de pacientes do plano antes de inserir o paciente.

## Documentação

- Roadmap manual atualizado para v21.5.
- Credenciais de demonstração consolidadas em `CREDENCIAIS_DE_TESTE.txt`.
- Documentados reset, testes opcionais do Compose e as exceções conhecidas de RLS.

## Itens não alterados intencionalmente

- Preços/limites dos planos comerciais não foram alterados: a proposta Solo/Essencial/Clínica Pro/Multiunidades precisa ser confirmada como decisão comercial antes de mexer em migrations e dados de assinatura.
- RLS em `app_users` e `refresh_tokens` não foi adicionado nesta revisão. Essas tabelas participam de login, refresh e bootstrap; aplicar políticas sem redesenhar o acesso de autenticação pode bloquear o próprio login ou induzir bypass inseguro. A exceção está explicitamente documentada.
- Limites funcionais de centros de custo, disponibilidade, bloqueios, folha, notificações, relatórios e assinatura digital continuam descritos como limitações do MVP.
- O frontend ainda não possui `package-lock.json`; não foi possível gerá-lo sem acesso ao registry npm nesta estação. A instalação continua usando `npm install`, portanto a reprodutibilidade exata das dependências permanece pendente.
- Não foi declarada aprovação da cobertura de 97% nem da suíte v21.5: a execução Docker/Maven/NPM não estava disponível nesta estação de geração.
