#!/bin/bash

echo "🔧 Resetting Flyway migration history..."
echo "========================================"
echo ""

# Try to connect to PostgreSQL and drop flyway_schema_history table

PGPASSWORD="postgres" psql -h localhost -U postgres -d aljawas_dev -c "
DROP TABLE IF EXISTS flyway_schema_history CASCADE;
DROP TABLE IF EXISTS usuarios CASCADE;
DROP TABLE IF EXISTS oauth_tokens CASCADE;
DROP TABLE IF EXISTS espacios CASCADE;
DROP TABLE IF EXISTS reservas CASCADE;
DROP TABLE IF EXISTS noticias CASCADE;
DROP TABLE IF EXISTS menus CASCADE;
DROP TABLE IF EXISTS pagos CASCADE;
DROP TABLE IF EXISTS perfiles_roles CASCADE;
DROP TABLE IF EXISTS perfiles CASCADE;
DROP TABLE IF EXISTS roles_permisos CASCADE;
DROP TABLE IF EXISTS permisos CASCADE;
DROP TABLE IF EXISTS roles CASCADE;
DROP TABLE IF EXISTS locales CASCADE;
" 2>&1 && echo "✅ Database cleaned successfully" || echo "⚠️  Could not clean database (psql might not be installed)"

