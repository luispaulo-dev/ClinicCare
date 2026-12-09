# ClinicCare v20.2 — Correção de rede do Testcontainers

## Diagnóstico da execução v20.1

No ambiente Linux Mint 22.3 / Docker Engine 29.10.1, 30 testes unitários passaram. A classe `PostgresApiIntegrationTest` falhou durante o `beforeAll` do Testcontainers porque o processo Maven, em container na rede bridge, não conseguiu acessar `host.docker.internal:32768`, endereço/porta publicados para o Ryuk.

O log mostrou Docker API 1.57 acessível e PostgreSQL/Ryuk iniciando; o erro ocorreu na conexão TCP do runner com o Ryuk. Portanto, não foi falha de regra de negócio nem de versão da API Docker.

## Alteração

`scripts/test-backend-docker.sh` agora executa o runner Maven com:

- `--network host` e `--ipc=host`;
- `DOCKER_HOST=unix:///var/run/docker.sock`;
- `TESTCONTAINERS_HOST_OVERRIDE=127.0.0.1`;
- socket Docker montado dentro do runner.

Em Docker Engine Linux, o runner compartilha a rede do host e deve alcançar pelo loopback as portas aleatórias publicadas pelos containers de teste. O Ryuk permanece habilitado; a suíte não reduz a limpeza automática nem ignora testes.

## Como validar

Na raiz do projeto:

```bash
sudo bash scripts/test-backend-docker.sh
```

Critério de aceite: `BUILD SUCCESS`, zero failures, zero errors, zero skipped, e o log deve mostrar o PostgreSQL 16 de Testcontainers iniciado e encerrado.

## Limitação

Essa alteração foi revisada estaticamente; não foi executada neste ambiente porque ele não possui Docker Engine. Se o timeout persistir, recolher o novo log completo e `docker ps -a --no-trunc` imediatamente após a falha.
