#!/bin/bash
# dev-stop.sh - Detiene BD y Backend

set -e

echo "⏹️  Deteniendo Aljawas Backend..."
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

echo "🛑 Deteniendo Docker Compose..."
$DOCKER_COMPOSE down

echo ""
echo "✅ Todo detenido correctamente"
echo "   Datos de BD preservados"
echo ""
echo "Para reanudar desarrollo:"
echo "   $DOCKER_COMPOSE up -d"
echo "   mvn -f app/pom.xml quarkus:dev"
