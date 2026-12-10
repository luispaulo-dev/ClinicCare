#!/usr/bin/env bash
set -Eeuo pipefail
ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"
HOST_ROOT_DIR="${HOST_PROJECT_DIR:-$ROOT_DIR}"
# Dentro do serviço "tests", o projeto está montado em /project (ROOT_DIR).
# HOST_ROOT_DIR é um caminho do host usado somente pelo Docker daemon nos binds
# dos containers filhos; esse caminho não existe necessariamente dentro deste container.
if [[ ! -d "$ROOT_DIR/backend" ]]; then
  echo "ERRO: diretório backend não encontrado na cópia do projeto montada em $ROOT_DIR." >&2
  exit 2
fi
if [[ "$HOST_ROOT_DIR" != /* ]]; then
  echo "ERRO: HOST_PROJECT_DIR precisa ser um caminho absoluto do host; recebido: $HOST_ROOT_DIR" >&2
  exit 2
fi

if [[ ! -S /var/run/docker.sock ]]; then
  echo "ERRO: /var/run/docker.sock não encontrado. Execute com sudo e confirme que o Docker Engine está ativo." >&2
  exit 2
fi

# O runner Maven compartilha a rede do host Linux. Assim, os ports publicados
# pelo Testcontainers (PostgreSQL e Ryuk) ficam acessíveis em 127.0.0.1 dentro
# do próprio runner. Não use host.docker.internal nesse cenário: no bridge
# padrão isso pode apontar para o gateway, onde a porta aleatória do Ryuk
# pode não ser alcançável (timeout observado na v20.1).
echo "[INFO] Executando Maven com acesso ao Docker Socket e rede host para Testcontainers..."
docker run --rm \
  --network host \
  --ipc=host \
  -e DOCKER_HOST=unix:///var/run/docker.sock \
  -e TESTCONTAINERS_HOST_OVERRIDE=127.0.0.1 \
  -v /var/run/docker.sock:/var/run/docker.sock \
  -v "$HOST_ROOT_DIR/backend:/workspace" \
  -v cliniccare_v20_maven_cache:/root/.m2 \
  -w /workspace \
  maven:3.9.9-eclipse-temurin-21 \
  mvn test
