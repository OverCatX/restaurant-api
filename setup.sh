#!/usr/bin/env bash
# One-time setup: secrets (.env), HTTPS certificate, frontend packages.
#   ./setup.sh            -> H2 database (nothing else to install)
#   ./setup.sh postgres   -> PostgreSQL in Docker (Lab 3 "dev" profile)
set -euo pipefail
cd "$(dirname "$0")"

DB="${1:-h2}"
RES=src/main/resources
ENV_FILE=$RES/.env

say() { printf '\n\033[1m%s\033[0m\n' "$*"; }

# ---------- 1. Backend .env with random secrets ----------
if [[ -f $ENV_FILE ]]; then
  say "1/4 $ENV_FILE already exists - keeping it"
else
  say "1/4 Creating $ENV_FILE with random secrets"
  ADMIN_PASSWORD=$(openssl rand -hex 8)
  if [[ $DB == postgres ]]; then
    DB_LINES="SPRING_PROFILES_ACTIVE=dev
SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/postgres
SPRING_DATASOURCE_USERNAME=manager
SPRING_DATASOURCE_PASSWORD=$(openssl rand -hex 12)"
  else
    DB_LINES="SPRING_PROFILES_ACTIVE=test
SPRING_DATASOURCE_URL=jdbc:h2:mem:restaurant;CIPHER=AES
SPRING_DATASOURCE_USERNAME=test
SPRING_DATASOURCE_PASSWORD=$(openssl rand -hex 8) $(openssl rand -hex 8)"
  fi
  cat > "$ENV_FILE" <<ENV
$DB_LINES
JWT_SECRET=$(openssl rand -hex 32)
DB_SECRET=$(openssl rand -hex 16)
SSL_KEYSTORE_PASSWORD=changeit
CORS_ALLOWED_ORIGIN=https://localhost:3001
ADMIN_USERNAME=admin
ADMIN_PASSWORD=$ADMIN_PASSWORD
GOOGLE_CLIENT_ID=
ENV
fi

# ---------- 2. HTTPS certificate ----------
if [[ -f $RES/keystore.p12 ]]; then
  say "2/4 $RES/keystore.p12 already exists - keeping it"
elif command -v mkcert >/dev/null; then
  say "2/4 Creating a trusted localhost certificate with mkcert"
  mkcert -install
  mkcert -pkcs12 -p12-file "$RES/keystore.p12" localhost 127.0.0.1
else
  say "2/4 mkcert not found - creating a self-signed certificate with keytool"
  echo "    (install mkcert for a certificate your browser trusts: brew install mkcert nss)"
  keytool -genkeypair -alias localhost -keyalg RSA -keysize 2048 -validity 365 \
    -dname "CN=localhost" -ext "SAN=dns:localhost,ip:127.0.0.1" -storetype PKCS12 \
    -keystore "$RES/keystore.p12" -storepass changeit -keypass changeit >/dev/null
fi

# ---------- 3. Database ----------
if [[ $DB == postgres ]]; then
  say "3/4 Starting PostgreSQL in Docker"
  docker compose --env-file "$ENV_FILE" up -d
else
  say "3/4 Using the in-memory H2 database (data is reset on every restart)"
fi

# ---------- 4. Frontend ----------
say "4/4 Installing frontend packages"
[[ -f restaurant-frontend/.env ]] || cp restaurant-frontend/.env.example restaurant-frontend/.env
(cd restaurant-frontend && npm install --silent)

say "Done. Admin account (from $ENV_FILE):"
grep -E '^ADMIN_(USERNAME|PASSWORD)=' "$ENV_FILE" | sed 's/^/    /'
cat <<'TXT'

Next:
    ./mvnw spring-boot:run                      # backend  -> https://localhost:8443
    cd restaurant-frontend && npm run dev       # frontend -> https://localhost:3001
TXT
