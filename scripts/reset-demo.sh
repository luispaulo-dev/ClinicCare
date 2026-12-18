#!/usr/bin/env bash
set -Eeuo pipefail
umask 077
ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"
BASELINE="$ROOT_DIR/backups/demo-baseline.dump"

if ! command -v docker >/dev/null 2>&1 || ! docker info >/dev/null 2>&1; then
  echo "ERRO: Docker indisponível. Execute este script com sudo e Docker ativo." >&2
  exit 2
fi
if [[ ! -s "$BASELINE" ]]; then
  echo "ERRO: referência não encontrada em backups/demo-baseline.dump." >&2
  echo "Inicie primeiro uma instalação com dados iniciais usando: sudo bash scripts/start-demo.sh" >&2
  exit 2
fi

# Valida o baseline ANTES de parar qualquer serviço.
echo "Validando a referência de demonstração..."
if ! docker compose exec -T db pg_restore --list < "$BASELINE" >/dev/null; then
  echo "ERRO: backups/demo-baseline.dump está inválido ou o banco não está acessível. Nenhum dado foi alterado." >&2
  echo "Inicie a stack com: sudo bash scripts/start-demo.sh" >&2
  exit 2
fi

echo "ATENÇÃO: este procedimento substitui os dados atuais do banco pela massa de demonstração salva."
echo "Antes da substituição, será criado um backup do banco atual em backups/; anexos e pgAdmin não serão alterados."
read -r -p "Digite RESTAURAR para continuar: " CONFIRM
if [[ "$CONFIRM" != "RESTAURAR" ]]; then
  echo "Operação cancelada; nenhum dado foi alterado."
  exit 0
fi

mkdir -p "$ROOT_DIR/backups"; chmod 700 "$ROOT_DIR/backups"
STAMP="$(date +%Y%m%d-%H%M%S)"
CURRENT_BACKUP="$ROOT_DIR/backups/banco-antes-do-reset-$STAMP.dump"

SERVICES_STOPPED=0
restart_services(){
  if [[ "$SERVICES_STOPPED" == "1" ]]; then
    echo "Religando API e frontend..."
    docker compose up -d --wait --wait-timeout 240 api frontend || true
    SERVICES_STOPPED=0
  fi
}
trap restart_services EXIT

echo "Parando API e frontend para evitar gravações durante a restauração..."
docker compose stop frontend api || true
SERVICES_STOPPED=1

echo "Salvando o estado atual em $CURRENT_BACKUP..."
docker compose exec -T db pg_dump -U cliniccare -d cliniccare -Fc > "$CURRENT_BACKUP"
docker compose exec -T db pg_restore --list < "$CURRENT_BACKUP" >/dev/null

echo "Restaurando a massa inicial de demonstração..."
docker compose exec -T db pg_restore --clean --if-exists --no-owner --single-transaction -U cliniccare -d cliniccare < "$BASELINE"

restart_services
trap - EXIT

echo
echo "Reset concluído. O estado anterior permanece preservado em: $CURRENT_BACKUP"
echo "Os arquivos do volume cliniccare_uploads e os dados do pgAdmin não foram restaurados nem apagados."
docker compose ps
