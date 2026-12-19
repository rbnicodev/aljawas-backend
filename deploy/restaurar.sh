#!/usr/bin/env bash
# Restaura una copia. Uso: ./restaurar.sh copias/bd-AAAAMMDD-HHMMSS.dump [copias/adjuntos-....tar.gz]
# BORRA la base de datos actual (y las fotos, si se indica el tar) y la sustituye por la copia.
set -euo pipefail
cd "$(dirname "$0")"
source ./comun.sh
BD=${1:?Indica el volcado .dump}
FOTOS=${2:-}

read -r -p "Se sustituirá la base de datos actual por $BD. Escribe RESTAURAR para seguir: " ok
[[ "$ok" == "RESTAURAR" ]] || { echo "Cancelado."; exit 1; }

docker compose stop backend
docker compose exec -T db sh -c 'dropdb -U "$POSTGRES_USER" --if-exists "$POSTGRES_DB" && createdb -U "$POSTGRES_USER" "$POSTGRES_DB"'
docker compose exec -T db sh -c 'pg_restore -U "$POSTGRES_USER" -d "$POSTGRES_DB" --no-owner' < "$BD"
if [[ -n "$FOTOS" ]]; then
  docker run --rm -v "$PWD":/d -v "$(realpath "$FOTOS")":/fotos.tar.gz:ro -w /d alpine:3 sh -c \
    'rm -rf datos/adjuntos && tar -xzf /fotos.tar.gz -C datos && chown -R 10001:10001 datos/adjuntos && chmod -R u=rwX,go=rX datos/adjuntos'
fi
docker compose start backend
./esperar-backend.sh
echo "Restaurado."
