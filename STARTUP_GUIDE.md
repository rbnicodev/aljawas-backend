# Aljawas Backend - Startup Guide

## Problemas Resueltos en Esta Sesión

### ✅ Configuración Fixed

Todos los warnings de configuración han sido resueltos:
- ✅ Removida dependencia `quarkus-oidc` de todos los módulos
- ✅ Agregada `quarkus-smallrye-jwt` al módulo auth
- ✅ Configuración OAuth con soporte para variables de entorno
- ✅ Claves RSA generadas para JWT (private-key.pem, public-key.pem)
- ✅ CORS correctamente configurado

### ✅ Compilación

```bash
mvn clean compile -DskipTests
# BUILD SUCCESS ✓
```

### ✅ Conexión a Base de Datos

La aplicación se conecta correctamente a PostgreSQL en `localhost:5432/aljawas_dev`

## Iniciar la Aplicación

### Requisito: Acceso Docker

La aplicación necesita Docker y docker-compose para ejecutar la base de datos PostgreSQL.

**En tu terminal con acceso Docker, ejecuta:**

```bash
# 1. Dar acceso a docker (solo necesario una vez)
sudo usermod -aG docker "$USER"
newgrp docker

# 2. IMPORTANTE: Limpiar base de datos si es primera vez o si hay errores de migración
cd /home/rmunoz/repos/aljawas-backend
./db-clean.sh

# 3. Iniciar dev mode (primera vez)
./dev-start.sh
```

### Siguientes arranques (mucho más rápido)

Una vez que Docker y PostgreSQL están corriendo, simplemente usa:

```bash
cd /home/rmunoz/repos/aljawas-backend
mvn -f app/pom.xml quarkus:dev
```

O si prefieres desde la raíz:

```bash
mvn quarkus:dev
```

### Parar la aplicación

```bash
# En la terminal de Quarkus: Ctrl+C
# Si quieres parar Docker también:
docker-compose down
```

### Si usas VS Code con Copilot

**Primera vez**:
```bash
# Terminal con acceso Docker:
cd /home/rmunoz/repos/aljawas-backend
./db-clean.sh      # Limpia BD y prepara para migraciones
./dev-start.sh     # Inicia Quarkus dev mode
```

**Siguientes veces**:
```bash
# Terminal en el proyecto:
mvn -f app/pom.xml quarkus:dev
```

La aplicación estará disponible en:
- API: http://localhost:8080
- Swagger UI: http://localhost:8080/swagger-ui
- OpenAPI JSON: http://localhost:8080/openapi.json
- pgAdmin: http://localhost:5050 (admin@aljawas.local / admin)

## Configuración de OAuth

Las credenciales de OAuth se leen desde variables de entorno:

```bash
export GOOGLE_CLIENT_ID=your-google-client-id
export GOOGLE_CLIENT_SECRET=your-google-secret
export FACEBOOK_CLIENT_ID=your-facebook-client-id
export FACEBOOK_CLIENT_SECRET=your-facebook-secret
export APPLE_CLIENT_ID=your-apple-client-id
export APPLE_CLIENT_SECRET=your-apple-secret
```

Defaults (para desarrollo):
```properties
quarkus.oidc.google.client-id=dummy-google-client-id
quarkus.oidc.google.credentials.secret=dummy-google-secret
quarkus.oidc.facebook.client-id=dummy-facebook-client-id
quarkus.oidc.facebook.credentials.secret=dummy-facebook-secret
quarkus.oidc.apple.client-id=dummy-apple-client-id
quarkus.oidc.apple.credentials.secret=dummy-apple-secret
```

## Cambios en Esta Sesión

### Commits

1. **fix(config): remove quarkus-oidc dependency and add default OAuth configuration**
   - Removida dependencia `quarkus-oidc` de 6 módulos
   - Agregada `quarkus-smallrye-jwt` al auth module
   - Configuración OAuth con env vars
   - Claves RSA generadas
   - CORS corregido

### Archivos Modificados

```
app/pom.xml
auth/pom.xml
users/pom.xml
reservations/pom.xml
menus/pom.xml
news/pom.xml
payments/pom.xml
app/src/main/resources/application.properties
auth/src/test/resources/application.properties
app/src/main/resources/META-INF/resources/private-key.pem (nuevo)
app/src/main/resources/META-INF/resources/public-key.pem (nuevo)
```

## Troubleshooting

### Error: docker-compose not found
```bash
# Algunos sistemas tienen docker compose como dos palabras
docker compose --version
```

### Error: permission denied while trying to connect to the docker API
```bash
# Necesitas acceso Docker
sudo usermod -aG docker "$USER"
newgrp docker
```

### Error: duplicate key value violates unique constraint "uk_roles_nombre"
```bash
# La base de datos tiene datos viejos/inconsistentes
# Limpiar completamente la BD:
./db-clean.sh

# Luego iniciar la aplicación
./dev-start.sh
```

### Error: port 5432 or 5050 already in use
```bash
# Detener containers existentes
docker-compose down

# O especificar otros puertos en docker-compose.yml
# ports:
#   - "5433:5432"  # Cambiar puerto de PostgreSQL
#   - "5051:80"    # Cambiar puerto de pgAdmin
```

### Ver logs de la base de datos
```bash
docker-compose logs -f aljawas-db
```

### Acceder a la consola de PostgreSQL
```bash
docker-compose exec aljawas-db psql -U postgres -d aljawas_dev
# En la consola psql:
# \dt                    - Ver tablas
# SELECT * FROM roles;   - Ver roles
# \q                     - Salir
```
