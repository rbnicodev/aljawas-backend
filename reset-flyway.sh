#!/bin/bash
set -e

echo "🔧 Resetting Flyway schema history..."

# PostgreSQL credentials from application.properties
DB_HOST="localhost"
DB_PORT="5432"
DB_NAME="aljawas_dev"
DB_USER="postgres"
DB_PASSWORD="postgres"

# Try multiple approaches to connect and reset
# Approach 1: Try docker exec if container exists
if command -v docker &> /dev/null; then
    echo "Attempting to connect via docker exec..."
    docker exec aljawas-postgres psql -U $DB_USER -d $DB_NAME -c "DROP TABLE IF EXISTS flyway_schema_history CASCADE;" 2>/dev/null && {
        echo "✅ Flyway history dropped via docker exec"
        exit 0
    }
fi

echo "⚠️  Could not access database to reset Flyway history."
echo "Solution: Stop the application, then:"
echo ""
echo "  Option 1 (Docker Desktop/Linux):"
echo "    docker exec aljawas-postgres psql -U postgres -d aljawas_dev -c 'DROP TABLE IF EXISTS flyway_schema_history CASCADE;'"
echo ""
echo "  Option 2 (pgAdmin web interface at http://localhost:5050):"
echo "    - Login with admin/admin"
echo "    - Connect to 'aljawas-postgres'"
echo "    - Query tool: DROP TABLE IF EXISTS flyway_schema_history CASCADE;"
echo ""
echo "  Option 3 (Complete database reset):"
echo "    - Stop Docker: docker-compose down"
echo "    - Remove volume: docker volume rm aljawas-backend_postgres_data"
echo "    - Restart: ./dev-start.sh"
