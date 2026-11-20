#!/bin/bash
# dev-start.sh - Inicia todo para desarrollo (BD + Backend)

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

# 3. Levantar docker-compose
echo "🗄️  Levantando base de datos..."
$DOCKER_COMPOSE up -d

# 4. Esperar a que PostgreSQL esté listo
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

echo ""

# 5. Verificar que el proyecto está en la ubicación correcta
if [ ! -f "app/pom.xml" ]; then
    echo "❌ No se encontró app/pom.xml. Ejecuta este script desde la raíz del proyecto."
    exit 1
fi

echo "✅ Proyecto encontrado"
echo ""

# 6. Compilar
echo "🔨 Compilando proyecto..."
mvn clean compile -q -DskipTests

echo ""
echo "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"
echo ""
echo "✨ ¡Todo listo! Backend iniciándose en modo dev..."
echo ""
echo "📡 Swagger UI:    http://localhost:8080/swagger-ui"
echo "🗄️  pgAdmin:       http://localhost:5050"
echo "   Email: admin@aljawas.local | Password: admin"
echo ""
echo "⏱️  El backend está compilando y aplicando migraciones Flyway..."
echo "   Espera a ver: 'Listening on: http://0.0.0.0:8080'"
echo ""
echo "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"
echo ""

# 7. Ejecutar Quarkus en dev mode
mvn -f app/pom.xml quarkus:dev

