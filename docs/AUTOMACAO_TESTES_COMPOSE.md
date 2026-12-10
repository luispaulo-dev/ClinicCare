# Inicialização e execução dos testes — ClinicCare v21.6

## Inicialização normal

O serviço `tests` está associado ao perfil Compose `test`. Ele não participa do `docker compose up` padrão. Assim, a subida normal inicia somente banco, API, frontend e pgAdmin; não executa suítes em segundo plano nem concorre com a demonstração.

```bash
sudo bash scripts/start-demo.sh
sudo docker compose ps
```

## Bateria completa sequencial

O orquestrador sobe os serviços e depois executa os testes frontend, backend e E2E em sequência, em containers descartáveis:

```bash
sudo bash scripts/start-and-test.sh
```

## Execução pelo serviço Compose opcional

```bash
sudo HOST_PROJECT_DIR="$PWD" docker compose --profile test run --rm tests
```

`HOST_PROJECT_DIR` precisa ser o caminho absoluto do projeto no host, pois os scripts abrem containers Node/Maven filhos via Docker Socket. Dentro do container `tests`, o código fica montado em `/project`; esse caminho não é usado como origem dos bind mounts do daemon.

## Observações

- Frontend, backend e Playwright são executados sequencialmente.
- Backend usa PostgreSQL descartável com Testcontainers.
- E2E usa a aplicação local em `http://localhost:5174`.
- O teste SuperAdmin é executado quando as variáveis `E2E_SUPER_ADMIN_EMAIL` e `E2E_SUPER_ADMIN_PASSWORD` são fornecidas. O script Docker as obtém do `.env` ou dos padrões locais e as repassa ao Playwright.
- Os testes E2E de convite revogam o convite criado no próprio cenário, evitando acúmulo de convites pendentes.
- Não use `docker compose down -v` para executar testes ou atualizar a aplicação: isso remove volumes persistentes.
- A presença dos testes não equivale a aprovação. Registre os resultados reais de execução e verifique testes ignorados, relatórios e logs.


Na v21.6 o serviço `tests` está no profile `test` e não inicia na subida normal. O `start-and-test.sh` sobe a aplicação e chama os scripts individuais em sequência, sem iniciar o serviço `tests` do Compose e sem duplicar a execução.
