#!/usr/bin/env bash
set -Eeuo pipefail
ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
# Sem docker.sock (auditoria M13): socket = root do host. O teste de integração
# Testcontainers roda no CI efêmero; localmente rodam os demais testes.
echo "[INFO] Executando testes backend sem acesso ao Docker Socket (integração Testcontainers fica para o CI)..."
docker run --rm \
  --security-opt no-new-privileges \
  -v "$ROOT_DIR/backend:/workspace" \
  -v cliniccare_maven_cache:/root/.m2 \
  -w /workspace \
  maven:3.9.9-eclipse-temurin-21 \
  mvn test -Dtest='!PostgresApiIntegrationTest,!TenantIsolationMatrixTest'
