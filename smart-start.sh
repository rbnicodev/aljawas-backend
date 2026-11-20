#!/bin/bash
set -e

echo "🚀 Aljawas Backend - Smart Dev Start"
echo "===================================="
echo ""

# Color codes
GREEN='\033[0;32m'
BLUE='\033[0;34m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color

CONTAINER_NAME="aljawas-db"
DB_HOST="localhost"
DB_PORT="5432"
DB_NAME="aljawas_dev"
DB_USER="postgres"
DB_PASSWORD="postgres"

# Detect docker command (docker-compose or docker compose)
if command -v docker-compose &> /dev/null; then
    DOCKER_COMPOSE="docker-compose"
elif docker compose version &> /dev/null 2>&1; then
    DOCKER_COMPOSE="docker compose"
else
    echo "❌ Neither 'docker-compose' nor 'docker compose' found!"
    exit 1
fi

echo -e "${BLUE}📦 Detected: $DOCKER_COMPOSE${NC}"
echo ""

# Check if container exists and is running
check_container_running() {
    if docker ps --format '{{.Names}}' 2>/dev/null | grep -q "^${CONTAINER_NAME}$"; then
        return 0  # Container is running
    else
        return 1  # Container is not running
    fi
}

# Check if container exists (even if stopped)
check_container_exists() {
    if docker ps -a --format '{{.Names}}' 2>/dev/null | grep -q "^${CONTAINER_NAME}$"; then
        return 0  # Container exists
    else
        return 1  # Container doesn't exist
    fi
}

# Wait for PostgreSQL to be ready
wait_for_postgres() {
    echo "⏳ Waiting for PostgreSQL to be ready..."
    local max_attempts=30
    local attempt=0
    
    while [ $attempt -lt $max_attempts ]; do
        if docker exec $CONTAINER_NAME pg_isready -U $DB_USER -d $DB_NAME 2>/dev/null | grep -q "accepting connections"; then
            echo -e "${GREEN}✅ PostgreSQL is ready!${NC}"
            return 0
        fi
        attempt=$((attempt + 1))
        sleep 1
    done
    
    echo "❌ PostgreSQL failed to start after $max_attempts attempts"
    return 1
}

# Check Docker socket permission
check_docker_access() {
    if ! docker ps &>/dev/null; then
        echo -e "${YELLOW}⚠️  Docker socket not accessible (expected in sandboxed environments)${NC}"
        echo "    This is a limitation - container must be started manually or via CI/CD"
        return 1
    fi
    return 0
}

echo "🔍 Checking Docker access..."
if ! check_docker_access; then
    echo ""
    echo -e "${YELLOW}📋 Docker Access Issue Detected:${NC}"
    echo "   The Docker socket is not accessible in this environment."
    echo "   "
    echo "   If the PostgreSQL container is already running externally,"
    echo "   you can still run:"
    echo "     mvn -f app/pom.xml quarkus:dev"
    echo ""
    echo "   Otherwise, start containers with:"
    echo "     $DOCKER_COMPOSE up -d"
    exit 1
fi

echo ""
echo "🔍 Checking container status..."

if check_container_running; then
    echo -e "${GREEN}✅ Container '$CONTAINER_NAME' is already running${NC}"
    echo "   Skipping Docker startup - going directly to Quarkus dev mode"
    
elif check_container_exists; then
    echo -e "${YELLOW}⚠️  Container '$CONTAINER_NAME' exists but is stopped${NC}"
    echo "   Starting container..."
    $DOCKER_COMPOSE up -d
    wait_for_postgres || exit 1
    
else
    echo -e "${BLUE}📦 Creating container for first time${NC}"
    echo "   This will take a moment..."
    $DOCKER_COMPOSE up -d
    wait_for_postgres || exit 1
fi

echo ""
echo "✅ Database container ready!"
echo ""
echo -e "${BLUE}🎯 Starting Quarkus in dev mode...${NC}"
echo "   (Flyway will auto-run any pending migrations)"
echo ""

# Run Quarkus dev
mvn -f app/pom.xml quarkus:dev -DskipTests

