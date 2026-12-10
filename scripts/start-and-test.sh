#!/usr/bin/env bash
set -Eeuo pipefail
ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"
export HOST_PROJECT_DIR="$ROOT_DIR"

if ! command -v docker >/dev/null 2>&1; then
  echo "ERRO: Docker CLI não encontrado." >&2
  exit 2
fi
if ! docker info >/dev/null 2>&1; then
  echo "ERRO: não foi possível acessar o Docker Engine. Execute com sudo." >&2
  exit 2
fi

echo "[1/4] Construindo e iniciando a aplicação; aguardando os healthchecks..."
bash "$ROOT_DIR/scripts/start-demo.sh"

echo "[2/4] Executando testes unitários, cobertura e build do frontend..."
bash "$ROOT_DIR/scripts/test-frontend-docker.sh"

echo "[3/4] Executando testes do backend (inclui PostgreSQL/Testcontainers)..."
bash "$ROOT_DIR/scripts/test-backend-docker.sh"

echo "[4/4] Executando testes E2E no navegador..."
bash "$ROOT_DIR/scripts/test-e2e-docker.sh"

echo
echo "SUCESSO: bateria de testes concluída. Os serviços ClinicCare continuam em execução."
docker compose ps
