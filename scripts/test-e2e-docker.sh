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
# Não use "source .env": valores com espaços são válidos no dotenv, mas viram
# comandos separados no Bash. O Compose injeta as variáveis no serviço de testes.
if [[ -z "${SUPER_ADMIN_EMAIL:-}" && -f "$ROOT_DIR/.env" ]]; then
  SUPER_ADMIN_EMAIL="$(sed -n 's/^SUPER_ADMIN_EMAIL=//p' "$ROOT_DIR/.env" | head -n1)"
fi
if [[ -z "${SUPER_ADMIN_PASSWORD:-}" && -f "$ROOT_DIR/.env" ]]; then
  SUPER_ADMIN_PASSWORD="$(sed -n 's/^SUPER_ADMIN_PASSWORD=//p' "$ROOT_DIR/.env" | head -n1)"
fi
SUPER_ADMIN_EMAIL="${SUPER_ADMIN_EMAIL:-superadmin@cliniccare.demo}"
SUPER_ADMIN_PASSWORD="${SUPER_ADMIN_PASSWORD:-ClinicCare_SuperAdmin_2026!}"
docker run --rm --network host --ipc=host \
  -v "$HOST_ROOT_DIR/frontend:/workspace" \
  -v cliniccare_v20_npm_cache:/root/.npm \
  -v cliniccare_v20_playwright_cache:/root/.cache/ms-playwright \
  -w /workspace \
  -e E2E_BASE_URL=http://localhost:5174 \
  -e E2E_SUPER_ADMIN_EMAIL="$SUPER_ADMIN_EMAIL" \
  -e E2E_SUPER_ADMIN_PASSWORD="$SUPER_ADMIN_PASSWORD" \
  node:22-bookworm \
  bash -lc 'npm ci --ignore-scripts --no-fund && npx playwright install --with-deps chromium && npm run test:e2e'
