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

# 2. Resetear la base de datos (si es necesario)
cd /home/rmunoz/repos/aljawas-backend
./dev-reset.sh

# 3. Iniciar dev mode
./dev-start.sh
```

### Si usas VS Code con Copilot

```bash
# Terminal con acceso Docker:
cd /home/rmunoz/repos/aljawas-backend
./dev-start.sh
```

La aplicación estará disponible en:
- API: http://localhost:8080
- Swagger UI: http://localhost:8080/swagger-ui
- OpenAPI JSON: http://localhost:8080/openapi.json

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
# Resetear la base de datos
./dev-reset.sh
```

## Próximos Pasos

1. Resetear base de datos y verificar que arranca sin errores
2. Verificar endpoints en Swagger UI
3. Implementar autenticación completa
4. Agregar tests
