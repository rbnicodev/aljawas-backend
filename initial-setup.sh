#!/bin/bash
set -e

echo "🧹 Clean Setup - Removing old database volume"
echo "=============================================="
echo ""

# Color codes
RED='\033[0;31m'
GREEN='\033[0;32m'
BLUE='\033[0;34m'
YELLOW='\033[1;33m'
NC='\033[0m'

VOLUME_NAME="aljawas-backend_postgres_data"

# Detect docker command
if command -v docker-compose &> /dev/null; then
    DOCKER_COMPOSE="docker-compose"
elif docker compose version &> /dev/null 2>&1; then
    DOCKER_COMPOSE="docker compose"
else
    echo "❌ Neither 'docker-compose' nor 'docker compose' found!"
    exit 1
fi

echo -e "${BLUE}📦 Using: $DOCKER_COMPOSE${NC}"
echo ""

# Check if docker socket is accessible
if ! docker ps &>/dev/null; then
    echo -e "${RED}❌ Docker socket not accessible${NC}"
    echo "   This is a limitation in sandboxed environments"
    exit 1
fi

echo "🔍 Checking for existing containers and volumes..."
echo ""

# Stop and remove containers
echo "⏹️  Stopping containers..."
$DOCKER_COMPOSE down 2>/dev/null || true
sleep 2

# Remove volume
if docker volume ls --format '{{.Name}}' 2>/dev/null | grep -q "^${VOLUME_NAME}$"; then
    echo -e "${YELLOW}🗑️  Removing old database volume: $VOLUME_NAME${NC}"
    docker volume rm $VOLUME_NAME 2>/dev/null || true
    sleep 1
fi

echo ""
echo -e "${GREEN}✅ Clean setup complete!${NC}"
echo ""
echo "🚀 Starting fresh containers with docker-compose up -d..."
$DOCKER_COMPOSE up -d

echo ""
echo "⏳ Waiting for PostgreSQL to be ready..."
sleep 10

echo -e "${GREEN}✅ Ready for development!${NC}"
echo ""
echo "Run:"
echo "  mvn -f app/pom.xml quarkus:dev"

