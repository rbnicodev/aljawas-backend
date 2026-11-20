#!/bin/bash
# Clean database and reset Flyway history

set -e

# Colors
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color

# Detect docker-compose command
if command -v docker-compose &> /dev/null; then
    DOCKER_COMPOSE="docker-compose"
elif docker compose version &> /dev/null; then
    DOCKER_COMPOSE="docker compose"
else
    echo -e "${RED}Error: docker-compose or 'docker compose' command not found${NC}"
    exit 1
fi

echo -e "${YELLOW}📦 Clean Database and Reset Flyway${NC}"
echo "==========================================="
echo ""

# Check if container is running
CONTAINER_STATUS=$($DOCKER_COMPOSE ps aljawas-db -q 2>/dev/null || echo "")

if [ -z "$CONTAINER_STATUS" ]; then
    echo -e "${YELLOW}⚠️  Database container not running. Starting...${NC}"
    $DOCKER_COMPOSE up -d
    sleep 5
fi

echo -e "${YELLOW}🗑️  Dropping database...${NC}"

# Remove database volume
$DOCKER_COMPOSE down -v

echo -e "${GREEN}✓ Volume removed${NC}"
echo ""

echo -e "${YELLOW}🚀 Starting fresh database...${NC}"
$DOCKER_COMPOSE up -d

# Wait for database to be ready
echo -e "${YELLOW}⏳ Waiting for database to be ready...${NC}"
for i in {1..30}; do
    if $DOCKER_COMPOSE exec -T aljawas-db pg_isready -U postgres &> /dev/null; then
        echo -e "${GREEN}✓ Database is ready${NC}"
        break
    fi
    if [ $i -eq 30 ]; then
        echo -e "${RED}✗ Database failed to start${NC}"
        exit 1
    fi
    echo -n "."
    sleep 1
done

echo ""
echo -e "${GREEN}✓ Database cleaned and ready for fresh migrations${NC}"
echo ""
echo -e "${YELLOW}Next step: Run dev-start.sh to start the application${NC}"
echo -e "${YELLOW}  $ ./dev-start.sh${NC}"
