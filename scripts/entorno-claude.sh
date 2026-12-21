#!/usr/bin/env bash
# Prepara una máquina Linux limpia (Claude Code en la nube, un contenedor...) para compilar y pasar los tests,
# igual que el CI: JDK 25, Maven, PostgreSQL con la BBDD aljawas_test y claves JWT de prueba.
# Idempotente: se puede ejecutar varias veces. Necesita acceso a internet y apt (Debian/Ubuntu).
set -euo pipefail

SUDO=""; COMO_PG="runuser -u postgres --"
if [ "$(id -u)" -ne 0 ]; then SUDO="sudo"; COMO_PG="sudo -u postgres"; fi
export DEBIAN_FRONTEND=noninteractive

if ! command -v curl >/dev/null || ! command -v openssl >/dev/null; then
  $SUDO apt-get update -qq && $SUDO apt-get install -y -qq curl ca-certificates openssl >/dev/null
fi

# --- JDK 25 (Temurin) ---
if ! java -version 2>&1 | grep -q '"25'; then
  $SUDO mkdir -p /opt/jdk-25
  curl -fsSL "https://api.adoptium.net/v3/binary/latest/25/ga/linux/$(uname -m | sed 's/x86_64/x64/;s/arm64/aarch64/')/jdk/hotspot/normal/eclipse" \
    | $SUDO tar -xz --strip-components=1 -C /opt/jdk-25
  $SUDO ln -sf /opt/jdk-25/bin/* /usr/local/bin/
fi
export JAVA_HOME=/opt/jdk-25

# --- Maven 3.9 ---
if ! mvn -v 2>/dev/null | grep -q 'Apache Maven 3.9'; then
  V=3.9.11
  $SUDO mkdir -p /opt/maven
  curl -fsSL "https://archive.apache.org/dist/maven/maven-3/$V/binaries/apache-maven-$V-bin.tar.gz" \
    | $SUDO tar -xz --strip-components=1 -C /opt/maven
  $SUDO ln -sf /opt/maven/bin/mvn /usr/local/bin/mvn
fi

# --- PostgreSQL con la BBDD de tests (usuario y contraseña postgres, como en el CI) ---
if ! command -v pg_ctlcluster >/dev/null && ! command -v psql >/dev/null; then
  $SUDO apt-get update -qq && $SUDO apt-get install -y -qq postgresql >/dev/null
fi
$SUDO service postgresql start >/dev/null 2>&1 || $SUDO pg_ctlcluster "$(ls /etc/postgresql)" main start || true
for i in $(seq 1 20); do $COMO_PG psql -qc 'SELECT 1' >/dev/null 2>&1 && break; sleep 1; done
$COMO_PG psql -qc "ALTER USER postgres PASSWORD 'postgres'"
$COMO_PG psql -tAc "SELECT 1 FROM pg_database WHERE datname = 'aljawas_test'" | grep -q 1 \
  || $COMO_PG psql -qc "CREATE DATABASE aljawas_test"

# --- Claves JWT efímeras (las reales nunca están en el repositorio) ---
D="$HOME/.config/aljawas/jwt"
if [ ! -f "$D/private-key.pem" ]; then
  mkdir -p "$D"
  openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out "$D/private-key.pem" 2>/dev/null
  openssl pkey -in "$D/private-key.pem" -pubout -out "$D/public-key.pem"
fi

java -version 2>&1 | head -1; mvn -v | head -1; psql --version
echo "Listo: mvn -B -ntp verify"
