#!/usr/bin/env bash
# Copia de la base de datos y de las fotos. Pensado para cron, cada noche:
#   30 4 * * * /home/ubuntu/aljawas/deploy/copia-seguridad.sh >> /home/ubuntu/aljawas/deploy/copias/registro.log 2>&1
# Guarda 14 días en el servidor y, si .env tiene RCLONE_DESTINO, las sube fuera (allí se guardan 90 días de bases de
# datos y todas las fotos). --solo-bd: solo la base de datos (antes de cada despliegue).
set -euo pipefail
cd "$(dirname "$0")"
set -a; source .env; set +a

FECHA=$(date +%Y%m%d-%H%M%S)
mkdir -p copias

docker compose exec -T db sh -c 'pg_dump -U "$POSTGRES_USER" -d "$POSTGRES_DB" -Fc' > "copias/bd-$FECHA.dump"
# Comprueba que el volcado se puede leer antes de darlo por bueno
docker compose exec -T db pg_restore --list < "copias/bd-$FECHA.dump" > /dev/null
echo "$(date -Is) Base de datos: copias/bd-$FECHA.dump ($(du -h "copias/bd-$FECHA.dump" | cut -f1))"

if [[ "${1:-}" != "--solo-bd" ]]; then
  tar -czf "copias/adjuntos-$FECHA.tar.gz" -C datos adjuntos
  echo "$(date -Is) Fotos: copias/adjuntos-$FECHA.tar.gz ($(du -h "copias/adjuntos-$FECHA.tar.gz" | cut -f1))"
fi

find copias -name 'bd-*.dump' -mtime +14 -delete
find copias -name 'adjuntos-*.tar.gz' -mtime +14 -delete

if [[ -n "${RCLONE_DESTINO:-}" ]]; then
  rclone copy "copias/bd-$FECHA.dump" "$RCLONE_DESTINO/bd/"
  rclone delete --min-age 90d "$RCLONE_DESTINO/bd/" || true
  # Las fotos se copian una a una y nunca se borran del remoto
  [[ "${1:-}" != "--solo-bd" ]] && rclone copy datos/adjuntos "$RCLONE_DESTINO/adjuntos/"
  echo "$(date -Is) Subido a $RCLONE_DESTINO"
else
  echo "$(date -Is) AVISO: sin RCLONE_DESTINO las copias solo están en este servidor." >&2
fi
