#!/bin/bash
# dev-reset.sh - Reset completo (elimina todo y vuelve a empezar)

set -e

echo "⚠️  RESET COMPLETO - Esto eliminará todos los contenedores y datos!"
echo ""
read -p "¿Estás seguro? (s/n): " -n 1 -r
echo
if [[ ! $REPLY =~ ^[Ss]$ ]]; then
    echo "Cancelado."
    exit 1
fi

echo ""

# Determinar el comando docker-compose correcto
if command -v docker-compose &> /dev/null; then
    DOCKER_COMPOSE="docker-compose"
elif docker compose version &> /dev/null; then
    DOCKER_COMPOSE="docker compose"
else
    echo "❌ docker-compose no está disponible"
    exit 1
fi

echo "🗑️  Eliminando contenedores y volúmenes..."
$DOCKER_COMPOSE down -v

echo "✅ Limpieza completada"
echo ""

echo "🚀 Arrancando desde cero (BD vacía; Flyway aplicará todas las migraciones)..."
echo ""
exec "$(dirname "$0")/dev-start.sh"
