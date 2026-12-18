#!/usr/bin/env bash
set -Eeuo pipefail
umask 077
ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

if ! command -v docker >/dev/null 2>&1; then echo "ERRO: Docker CLI não encontrado." >&2; exit 2; fi
if ! docker info >/dev/null 2>&1; then echo "ERRO: não foi possível acessar o Docker Engine. Execute com sudo." >&2; exit 2; fi
if ! command -v openssl >/dev/null 2>&1; then echo "ERRO: openssl é necessário para gerar segredos locais." >&2; exit 2; fi

random_secret(){ openssl rand -hex 32; }
set_env(){ local key="$1" value="$2"; if grep -qE "^${key}=" .env 2>/dev/null; then sed -i "s|^${key}=.*|${key}=${value//|/\|}|" .env; else printf '%s=%s\n' "$key" "$value" >> .env; fi; }

if [[ ! -f .env ]]; then
  echo "Instalação v21.7 usa volumes novos; dados de versões anteriores permanecem intactos nos volumes antigos."
  cp .env.example .env
  chmod 600 .env
  echo "Arquivo .env local criado. Gerando credenciais fortes para uma instalação nova."
  for key in POSTGRES_PASSWORD APP_DB_PASSWORD PGADMIN_PASSWORD JWT_SECRET; do set_env "$key" "$(random_secret)"; done
  set_env SUPER_ADMIN_PASSWORD "$(random_secret)"
else
  echo "Arquivo .env existente preservado para não perder compatibilidade com o banco persistente."
fi
# Em uma atualização, nunca altere automaticamente credenciais de um volume já inicializado.
for key in POSTGRES_PASSWORD APP_DB_PASSWORD PGADMIN_PASSWORD JWT_SECRET; do
  current="$(grep -m1 -E "^${key}=" .env | cut -d= -f2- || true)"
  if [[ -z "$current" ]]; then echo "ERRO: $key está vazio em .env. Preencha-o com o valor da instalação atual." >&2; exit 2; fi
  if [[ ${#current} -lt 32 ]]; then echo "AVISO: $key possui menos de 32 caracteres. O valor foi preservado para não quebrar a conexão com um banco existente; avalie uma rotação coordenada antes de expor o serviço." >&2; fi
done
# Demo accounts/billing simulation are enabled only for this local presentation run:
# flags NÃO são persistidas no .env (um `docker compose up` posterior sobe sem demo).
set_env DEMO_SEED_ENABLED false
set_env BILLING_SIMULATION false
set_env SPRING_FLYWAY_LOCATIONS 'classpath:db/migration'
set_env SPRINGDOC_ENABLED false
export DEMO_SEED_ENABLED=true
export BILLING_SIMULATION=true
export SPRING_FLYWAY_LOCATIONS='classpath:db/migration,classpath:db/demo'
export SPRINGDOC_ENABLED=false
if ! grep -q '^SUPER_ADMIN_EMAIL=' .env || [[ -z "$(grep -m1 '^SUPER_ADMIN_EMAIL=' .env | cut -d= -f2-)" ]]; then set_env SUPER_ADMIN_EMAIL superadmin@cliniccare.local; fi
super_admin_password="$(grep -m1 '^SUPER_ADMIN_PASSWORD=' .env | cut -d= -f2- || true)"
if [[ -z "$super_admin_password" ]]; then set_env SUPER_ADMIN_PASSWORD "$(random_secret)"; fi
chmod 600 .env

export HOST_PROJECT_DIR="$ROOT_DIR"
docker compose config -q
echo "Construindo e iniciando ClinicCare v21.7; testes não iniciam automaticamente. pgAdmin/Swagger não são expostos."
docker compose up -d --build --wait --wait-timeout 240

BASELINE="$ROOT_DIR/backups/demo-baseline.dump"
if [[ ! -s "$BASELINE" ]]; then
  mkdir -p "$ROOT_DIR/backups"; chmod 700 "$ROOT_DIR/backups"; TMP_FILE="$(mktemp "$ROOT_DIR/backups/.demo-baseline.XXXXXX")"; trap 'rm -f "$TMP_FILE"' EXIT
  echo "Criando a referência inicial da demonstração..."
  docker compose exec -T db pg_dump -U cliniccare -d cliniccare -Fc > "$TMP_FILE"
  docker compose exec -T db pg_restore --list < "$TMP_FILE" >/dev/null
  mv "$TMP_FILE" "$BASELINE"; trap - EXIT
else echo "Referência de demonstração existente preservada."; fi

echo
echo "ClinicCare disponível em http://localhost:5174"
echo "pgAdmin (opcional, somente local): docker compose --profile admin-tools up -d pgadmin"
echo "Credenciais de acesso: .env (mantenha o arquivo fora de compartilhamento público)."
docker compose ps
