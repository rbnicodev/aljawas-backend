#!/bin/bash
# dev-start.sh - Inicia Quarkus en modo desarrollo
# Prerequisito: Docker y PostgreSQL container ya corriendo
# Si no está corriendo, este script lo inicia automáticamente

set -e

echo "🚀 Iniciando Aljawas Backend en modo desarrollo..."
echo ""

# 1. Verificar Docker
echo "✅ Verificando Docker..."
if ! command -v docker &> /dev/null; then
    echo "❌ Docker no está instalado. Por favor instala Docker."
    exit 1
fi

if ! docker ps &> /dev/null; then
    echo "❌ Docker daemon no está corriendo. Por favor inicia Docker."
    exit 1
fi

echo "✅ Docker está corriendo"
echo ""

# 2. Determinar el comando docker-compose correcto
if command -v docker-compose &> /dev/null; then
    DOCKER_COMPOSE="docker-compose"
elif docker compose version &> /dev/null; then
    DOCKER_COMPOSE="docker compose"
else
    echo "❌ docker-compose no está instalado. Por favor instala Docker Compose."
    exit 1
fi

echo "✅ Usando: $DOCKER_COMPOSE"
echo ""

# 3. Verificar si el contenedor ya está corriendo
CONTAINER_STATUS=$($DOCKER_COMPOSE ps aljawas-db -q 2>/dev/null || echo "")

if [ -z "$CONTAINER_STATUS" ]; then
    echo "🗄️  Base de datos no está corriendo. Levantando..."
    $DOCKER_COMPOSE up -d
    
    # Esperar a que PostgreSQL esté listo
    echo "⏳ Esperando a que PostgreSQL esté listo..."
    for i in {1..30}; do
        if $DOCKER_COMPOSE exec -T aljawas-db pg_isready -U postgres &> /dev/null; then
            echo "✅ PostgreSQL está listo"
            break
        fi
        if [ $i -eq 30 ]; then
            echo "❌ PostgreSQL no respondió en 30 segundos"
            exit 1
        fi
        sleep 1
    done
else
    echo "✅ Base de datos ya está corriendo"
fi

# BBDD de los tests de integración (app), separada de la de desarrollo
if ! $DOCKER_COMPOSE exec -T aljawas-db psql -U postgres -tAc "SELECT 1 FROM pg_database WHERE datname='aljawas_test'" | grep -q 1; then
    echo "🧪 Creando la base de datos de tests aljawas_test..."
    $DOCKER_COMPOSE exec -T aljawas-db psql -U postgres -c "CREATE DATABASE aljawas_test" > /dev/null
fi

echo ""

# 4. Verificar que el proyecto está en la ubicación correcta
if [ ! -f "app/pom.xml" ]; then
    echo "❌ No se encontró app/pom.xml. Ejecuta este script desde la raíz del proyecto."
    exit 1
fi

echo "✅ Proyecto encontrado"
echo ""

echo "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"
echo ""
echo "✨ Iniciando backend en modo dev..."
echo ""
echo "📡 Swagger UI:    http://localhost:8080/swagger-ui"
echo "🗄️  pgAdmin:       http://localhost:5050"
echo "   Email: admin@aljawas.local | Password: admin"
echo ""
echo "⏱️  Esperando a ver: 'Listening on: http://0.0.0.0:8080'"
echo ""
echo "💡 Tip: Próximos arranques solo necesitas: mvn -f app/pom.xml quarkus:dev"
echo ""
echo "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"
echo ""

# 5. Claves JWT (fuera del repo). Se generan solo si no existen.
JWT_DIR="$HOME/.config/aljawas/jwt"
if [ ! -f "$JWT_DIR/private-key.pem" ] || [ ! -f "$JWT_DIR/public-key.pem" ]; then
    echo "🔑 Generando claves JWT en $JWT_DIR ..."
    mkdir -p "$JWT_DIR"
    chmod 700 "$JWT_DIR"
    openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out "$JWT_DIR/private-key.pem"
    openssl pkey -in "$JWT_DIR/private-key.pem" -pubout -out "$JWT_DIR/public-key.pem"
    chmod 600 "$JWT_DIR/private-key.pem"
fi

# 6. Ejecutar Quarkus en dev mode
mvn -f app/pom.xml quarkus:dev

