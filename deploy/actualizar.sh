#!/usr/bin/env bash
# Despliega una versión del backend (la usa el CD de GitHub). Uso: ./actualizar.sh [version]   (por defecto, latest)
# Si la nueva no arranca sana, vuelve a la anterior. Ojo: las migraciones de base de datos no se deshacen, así que
# volver atrás solo es seguro si la versión nueva no traía migraciones incompatibles.
set -euo pipefail
cd "$(dirname "$0")"

NUEVA=${1:-latest}
ANTERIOR=$(grep -E '^ALJAWAS_VERSION=' .env | cut -d= -f2 || true)

fijar() { sed -i "s|^ALJAWAS_VERSION=.*|ALJAWAS_VERSION=$1|" .env; }

# Copia de la base de datos antes de migrar
./copia-seguridad.sh --solo-bd

# Sin ellas no hay notificaciones push, pero la app funciona: un fallo aquí no frena el despliegue
./claves-push.sh || echo "No se han podido crear las claves de notificaciones push." >&2

# Primero se descarga: si la versión no existe, no se toca nada
ALJAWAS_VERSION="$NUEVA" docker compose pull backend
fijar "$NUEVA"
docker compose up -d --remove-orphans
if ./esperar-backend.sh; then
  docker image prune -f >/dev/null
  echo "Desplegada la versión $NUEVA."
else
  echo "Fallo: vuelvo a la versión ${ANTERIOR:-latest}." >&2
  fijar "${ANTERIOR:-latest}"
  docker compose up -d
  ./esperar-backend.sh || true
  exit 1
fi
