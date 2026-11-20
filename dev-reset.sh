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
echo "🗑️  Eliminando contenedores y volúmenes..."
docker-compose down -v

echo "✅ Limpieza completada"
echo ""

echo "🗄️  Levantando BD desde cero..."
docker-compose up -d

echo "⏳ Esperando a que PostgreSQL esté listo..."
for i in {1..30}; do
    if docker-compose exec -T aljawas-db pg_isready -U postgres &> /dev/null; then
        echo "✅ PostgreSQL está listo"
        break
    fi
    if [ $i -eq 30 ]; then
        echo "❌ PostgreSQL no respondió"
        exit 1
    fi
    sleep 1
done

echo ""
echo "🔨 Compilando..."
mvn clean compile -q -DskipTests

echo ""
echo "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"
echo ""
echo "✨ Reset completado. Iniciando backend..."
echo ""
echo "📡 Swagger UI:    http://localhost:8080/swagger-ui"
echo "🗄️  pgAdmin:       http://localhost:5050"
echo ""
echo "⏱️  Flyway aplicará todas las migraciones (V1-V7)..."
echo ""
echo "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"
echo ""

mvn -f app/pom.xml quarkus:dev
