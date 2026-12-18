#!/usr/bin/env bash
set -Eeuo pipefail
ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
HOST_ROOT_DIR="${HOST_PROJECT_DIR:-$ROOT_DIR}"

# Dentro do serviço "tests", o projeto está montado em /project (ROOT_DIR).
# HOST_ROOT_DIR é um caminho do host usado somente pelo Docker daemon nos binds
# dos containers filhos; esse caminho não existe necessariamente dentro deste container.
if [[ ! -d "$ROOT_DIR/frontend" ]]; then
  echo "ERRO: diretório frontend não encontrado na cópia do projeto montada em $ROOT_DIR." >&2
  exit 2
fi
if [[ "$HOST_ROOT_DIR" != /* ]]; then
  echo "ERRO: HOST_PROJECT_DIR precisa ser um caminho absoluto do host; recebido: $HOST_ROOT_DIR" >&2
  exit 2
fi
if ! command -v docker >/dev/null 2>&1; then
  echo "ERRO: Docker CLI não encontrado. Instale o Docker Engine e o plugin Compose v2." >&2
  exit 2
fi
if ! docker info >/dev/null 2>&1; then
  echo "ERRO: não foi possível acessar o Docker Engine. Execute com sudo ou verifique o serviço Docker." >&2
  exit 2
fi
docker run --rm \
  -v "$HOST_ROOT_DIR/frontend:/workspace" \
  -v cliniccare_v20_npm_cache:/root/.npm \
  -w /workspace \
  node:22-bookworm \
  bash -lc 'npm ci --ignore-scripts --no-fund && npm test && npm run test:coverage && npm run build'
