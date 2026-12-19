#!/usr/bin/env bash
# Espera a que el backend esté sano (máximo 3 minutos). Sale con error si no lo consigue.
set -euo pipefail
cd "$(dirname "$0")"
for _ in $(seq 1 36); do
  estado=$(docker inspect --format '{{.State.Health.Status}}' "$(docker compose ps -q backend)" 2>/dev/null || echo "")
  [[ "$estado" == "healthy" ]] && { echo "Backend sano."; exit 0; }
  sleep 5
done
echo "El backend no está sano tras 3 minutos. Últimos registros:" >&2
docker compose logs --tail 80 backend >&2
exit 1
