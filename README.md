# ClinicCare

Sistema de gestão para clínicas de fisioterapia, terapia ocupacional,
psicologia e áreas afins. A ideia é reunir num lugar só a agenda, o
prontuário, o financeiro e um portal para o paciente acompanhar o
próprio atendimento.

Hoje ele é um MVP funcional: dá para cadastrar clínica ou profissional
autônomo, convidar a equipe, cadastrar pacientes, agendar, registrar
evoluções e controlar o financeiro básico. Cobrança recorrente de
verdade, WhatsApp oficial, TISS e NFS-e ainda estão no caminho.

## Stack

- **Backend:** Java 21, Spring Boot, Spring Security com JWT
- **Frontend:** React, TypeScript e Vite
- **Banco:** PostgreSQL 16, com migrations Flyway e Row Level Security
  para isolar os dados de cada clínica
- **Ambiente:** Docker Compose, com Nginx servindo o frontend

## Rodando localmente

Você só precisa de Docker com Compose v2. Não precisa instalar Java
nem Node.

```bash
bash scripts/start-demo.sh
```

Na primeira execução o script cria o `.env` a partir do
`.env.example`, gera as senhas e sobe tudo com uma massa de dados
fictícia para você navegar pelo sistema. Depois é só abrir
http://localhost:5174.

As contas dessa massa de demonstração estão em
`CREDENCIAIS_DE_TESTE.txt`. São usuários inventados, que só existem
nesse ambiente local. Não use dados reais de paciente aqui.

Se você já tinha uma instalação anterior e quer manter os dados,
copie o `.env` antigo para a pasta nova antes de rodar o script. Os
volumes do Docker têm nome fixo, então gerar senha nova contra um
banco que já existe vai impedir a conexão.

Para acompanhar os serviços:

```bash
docker compose ps
docker compose logs -f api
```

Endereços locais:

| Serviço | Endereço |
|---|---|
| Aplicação | http://localhost:5174 |
| API | http://localhost:8080/api |
| Health da API | http://localhost:8080/actuator/health |
| pgAdmin (opcional) | http://localhost:5050 |

O pgAdmin não sobe junto com a aplicação. Se quiser usar:
`docker compose --profile admin-tools up -d pgadmin` e conecte no
host `db`, banco `cliniccare`, com a senha do seu `.env`.

## Primeiro acesso

1. Na tela inicial, clique em **Criar conta gratuita**.
2. Escolha se é uma clínica com equipe ou um profissional autônomo.
3. A conta entra num período de avaliação de 14 dias.
4. Com equipe, convide os funcionários pela tela **Equipe**. Cada
   convite gera um link e o acesso só libera depois da aprovação.
5. Cadastre os pacientes, vincule aos profissionais e comece a usar
   a **Agenda** e os **Prontuários**.

## Testes

```bash
bash scripts/start-and-test.sh
```

Esse script sobe a aplicação e roda as suítes do frontend, do backend
e os testes de ponta a ponta. Se preferir rodar separado:

```bash
bash scripts/test-frontend-docker.sh
bash scripts/test-backend-docker.sh
bash scripts/test-e2e-docker.sh
```

## Estrutura

```text
ClinicCare/
├── backend/          API em Spring Boot
├── frontend/         SPA em React + TypeScript
├── initdb/           criação do usuário do banco sem BYPASSRLS
├── scripts/          scripts de subida, teste e reset da demo
└── docker-compose.yml
```

## Limitações atuais

- O pagamento ainda é simulado, não há gateway integrado.
- A assinatura do prontuário é eletrônica simples, não é ICP-Brasil.
- Ainda não há lembrete por WhatsApp, TISS nem emissão de NFS-e.
- Não é um sistema pronto para dados reais de saúde. Antes disso
  faltam, entre outras coisas, backup com restore testado e uma
  revisão completa de LGPD.

## Comandos do dia a dia

```bash
docker compose up -d --build   # recria as imagens após mudar código
docker compose restart api     # reinicia só a API
docker compose down            # para tudo mantendo os dados
bash scripts/reset-demo.sh     # volta a demo para a massa inicial
```

Evite `docker compose down -v`: ele apaga os volumes, ou seja, o
banco e os anexos vão junto.
