#!/bin/bash
# dev-stop.sh - Detiene BD y Backend

set -e

echo "⏹️  Deteniendo Aljawas Backend..."
echo ""

echo "🛑 Deteniendo Docker Compose..."
docker-compose down

echo ""
echo "✅ Todo detenido correctamente"
echo "   Datos de BD preservados"
echo ""
echo "Para reanudar desarrollo:"
echo "   docker-compose up -d"
echo "   mvn -f app/pom.xml quarkus:dev"
