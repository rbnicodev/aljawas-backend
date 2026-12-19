# 🏠 Aljawas Backend API

[![CI](https://github.com/rbnicodev/aljawas-backend/actions/workflows/ci.yml/badge.svg?branch=develop)](https://github.com/rbnicodev/aljawas-backend/actions/workflows/ci.yml)

Backend moderno para gestión de locales de ocio (reservas, noticias, menús, pagos). Construido con **Quarkus**, **PostgreSQL**, **Flyway**, **OAuth2**, y **JWT**.

**Version**: 0.1.0-MVP  
**Status**: ✅ APIs Core Implementadas

---

## 📚 Documentación

### 🎯 Para Nuevos Desarrolladores
- **[AGENTS.md](./AGENTS.md)** ⭐ **LEER PRIMERO** - Setup, **Git Flow**, workflow, convenciones
- **[docs/REQUIRES_ROLE_SPECIFICATION.md](./docs/REQUIRES_ROLE_SPECIFICATION.md)** - RBAC & `@Secure(permissions)` (ver nota de estado en el documento)
- **[docs/TODOS.md](./docs/TODOS.md)** - Feature tracking y próximas fases

### ⚠️ GIT FLOW OBLIGATORIO
Este proyecto usa **Git Flow**. Nunca commits directos a `master` o `develop`.

**Resumen rápido:**
- Nuevas features → `git checkout -b feature/nombre` desde `develop`
- Crear Pull Request contra `develop`
- Mergear con `--no-ff` después de aprobación
- Para releases → crear `release/X.Y.Z`, mergear a `master` + `develop`, crear tag

**Lee [AGENTS.md - Git Flow](./AGENTS.md#-git-flow-workflow-obligatorio) para detalles completos.**

### 🔗 Para Integración
- **[docs/FRONTEND_ANALYSIS.md](./docs/FRONTEND_ANALYSIS.md)** - Requisitos del frontend
- **[docs/API.md](./docs/API.md)** - Contrato de la API: formato de respuesta, auth, paginación y códigos de error (el detalle de endpoints está en `/openapi.json`)

---

## 📡 Swagger/OpenAPI (Interfaz Interactiva)

Una vez que la app está corriendo:

- **Swagger UI**: http://localhost:8080/swagger-ui ← **Prueba endpoints desde aquí**
- **OpenAPI JSON**: http://localhost:8080/openapi.json

---

## 🚀 Quick Start (3 pasos)

### ⭐ Opción Recomendada (Todo automático)
```bash
./dev-start.sh
```
Los scripts están corregidos para funcionar con `docker compose` y `docker-compose` indistintamente.

### 1️⃣ Levantar Base de Datos (Manual)
```bash
# Funciona con ambos:
docker compose up -d    # Docker Desktop (versión nueva)
# O
docker-compose up -d    # Docker Compose standalone (versión antigua)
```

Verifica que esté lista:
```bash
docker compose ps
# aljawas-db should be "healthy" ✅
```

### 2️⃣ Compilar y Ejecutar Backend
```bash
mvn clean compile
mvn -f app/pom.xml quarkus:dev
```

Espera a ver: `Listening on: http://0.0.0.0:8080`

### 3️⃣ Abre Swagger UI
Visita: **http://localhost:8080/swagger-ui**

¡Listo! Prueba todos los endpoints desde allí.

---

## 📋 Requisitos Previos

- **Java 17+** (verificar: `java -version`)
- **Maven 3.8+** (verificar: `mvn -v`)
- **Docker & Docker Compose** (verificar: `docker -v`)
- **Git**

### Instalación Rápida

#### macOS (Homebrew)
```bash
brew install java17 maven docker
```

#### Ubuntu/Debian
```bash
sudo apt-get update
sudo apt-get install openjdk-17-jdk maven docker.io docker-compose
sudo usermod -aG docker $USER  # Para usar docker sin sudo
```

#### Windows
Descargar e instalar:
- [JDK 17](https://www.oracle.com/java/technologies/downloads/)
- [Maven](https://maven.apache.org/download.cgi)
- [Docker Desktop](https://www.docker.com/products/docker-desktop)

---

## 🏗️ Estructura del Proyecto

```
aljawas-backend/
├── pom.xml                      # Parent POM (versiones, dependencias)
├── docker-compose.yml           # PostgreSQL + pgAdmin
├── AGENTS.md                    # Workflow de desarrollo ⭐
├── README.md                    # Este archivo
├── app/                         # Módulo raíz Quarkus (orquestador)
│   ├── pom.xml
│   └── src/main/resources/
│       ├── application.properties
│       └── db/migration/        # Flyway V1-V7
├── auth/                        # OAuth2 & JWT
├── users/                       # Users API
├── reservations/                # Day Reservations API
├── news/                        # News/Bulletin Board API
├── menus/                       # Menus API
├── payments/                    # Payments API
├── shared/                      # Código compartido (DTOs, models)
└── docs/
    ├── TODOS.md
    ├── FRONTEND_ANALYSIS.md
    ├── API_CONTRACTS.md
    └── REQUIRES_ROLE_SPECIFICATION.md
```

---

## 🛠️ Tecnologías

| Componente | Versión |
|-----------|---------|
| **Framework** | Quarkus 3.x |
| **Lenguaje** | Java 17+ |
| **Build** | Maven 3.8+ |
| **BD** | PostgreSQL 15 |
| **Migraciones** | Flyway |
| **Autenticación** | OAuth2 / OIDC |
| **JWT** | SmallRye JWT |
| **API Docs** | OpenAPI / Swagger UI |
| **Testing** | JUnit 5 |

---

## 🔄 Flujo de Trabajo Local

### Desarrollo con Hot Reload

```bash
# Terminal 1: Base de datos
docker-compose up -d

# Terminal 2: Backend (recarga automática)
mvn -f app/pom.xml quarkus:dev

# Terminal 3: Tests (opcional)
mvn test
```

La app estará disponible en: **http://localhost:8080**

### Hot Reload Automático

En modo dev, Quarkus **recompila automáticamente**:
1. Modifica archivo `.java`
2. Guarda
3. ¡Recarga automática en la app!

No necesitas detener/reiniciar.

---

## 📡 Endpoints Disponibles

### 🌐 Health Check
```
GET /q/health              # Health check Quarkus
GET /q/health/ready        # Readiness probe
GET /q/health/live         # Liveness probe
```

### 👥 Users API
```
GET  /api/users            # Listar usuarios
GET  /api/users/{id}       # Obtener usuario
```

### 📅 Day Reservations API
```
GET    /api/reservations/day        # Listar reservas
POST   /api/reservations/day        # Crear reserva
PUT    /api/reservations/day/{id}   # Actualizar
DELETE /api/reservations/day/{id}   # Cancelar
```

### 📰 News/Bulletin Board API
```
GET    /api/news               # Listar noticias publicadas
POST   /api/news               # Crear noticia
PUT    /api/news/{id}          # Editar
DELETE /api/news/{id}          # Eliminar
POST   /api/news/{id}/publish  # Publicar
```

### 🍽️ Menus API
```
GET    /api/menus              # Listar menús
POST   /api/menus              # Crear menú
PUT    /api/menus/{id}         # Editar
DELETE /api/menus/{id}         # Eliminar
```

### 💳 Payments API
```
GET  /api/payments               # Listar pagos
POST /api/payments               # Registrar pago
GET  /api/payments/balance       # Balance del usuario
```

**Nota**: Todos requieren JWT válido en header `Authorization: Bearer {token}`

**Ver todos los endpoints**: Visita **Swagger UI** en http://localhost:8080/swagger-ui

---

## 🔐 Autenticación

### OAuth2 / OIDC

Soportamos:
- **Google OAuth**
- **Facebook OAuth**
- **Apple Sign In**

### Flujo de Autenticación

1. Frontend redirige a provider (Google/Facebook/Apple)
2. User inicia sesión con provider
3. Provider redirige a `/callback?code=...`
4. Backend intercambia code por ID token
5. Backend genera JWT interno
6. Frontend almacena JWT en localStorage
7. Requests posteriores llevan JWT: `Authorization: Bearer {token}`

### JWT Claims

```json
{
  "sub": "usuario_id",
  "email": "user@example.com",
  "local_id": "local_id",
  "permissions": ["reservations.listar", "payments.listar"],
  "is_god": false,
  "exp": 1234567890,
  "iat": 1234567800
}
```

---

## 🗄️ Database Management

### pgAdmin (Interfaz Web)

Acceso: **http://localhost:5050**
- Email: `admin@aljawas.local`
- Contraseña: `admin`

**Agregar servidor**:
1. Right-click "Servers" → Register → Server
2. General tab: nombre = "aljawas-db"
3. Connection tab:
   - Hostname: `aljawas-db`
   - User: `postgres`
   - Password: `postgres`

### Línea de Comandos

```bash
# Conectar a BD
docker exec -it aljawas-db psql -U postgres -d aljawas_dev

# Ver tablas
\dt

# Ver migraciones ejecutadas
SELECT * FROM flyway_schema_history;

# Ver estructura de tabla
\d usuarios

# Salir
\q
```

### Backup & Restore

```bash
# Backup
docker exec aljawas-db pg_dump -U postgres aljawas_dev > backup.sql

# Restore
docker exec -i aljawas-db psql -U postgres aljawas_dev < backup.sql

# Reset completo
docker-compose down -v
docker-compose up -d
```

---

## 🧪 Testing

### Ejecutar Tests

Los tests de `app` usan una BBDD PostgreSQL propia (`aljawas_test`) que Flyway limpia y migra en cada ejecución; el resto de módulos usan H2 en memoria. Créala una vez:

```bash
docker exec aljawas-db psql -U postgres -c "CREATE DATABASE aljawas_test"
```

```bash
# Todos los tests
mvn test

# Tests de módulo específico
mvn -f users/pom.xml test
mvn -f payments/pom.xml test

# Con cobertura
mvn test jacoco:report
```

### Escribir Nuevos Tests

```java
@QuarkusTest
class UsuarioResourceTest {
    
    @Test
    void testListUsers() {
        given()
            .when().get("/api/users")
            .then().statusCode(200);
    }
}
```

---

## 🗂️ Database Migrations (Flyway)

### Ubicación

```
app/src/main/resources/db/migration/
├── V1__init.sql
├── V2__add_oauth.sql
├── V3__usuario_fields.sql
├── V4__add_reservas_day.sql
├── V5__add_noticias.sql
├── V6__add_menus.sql
└── V7__add_pagos.sql
```

### Crear Nueva Migración

```bash
# 1. Crear archivo
touch app/src/main/resources/db/migration/V8__my_changes.sql

# 2. Escribir SQL
-- Archivo: V8__my_changes.sql
CREATE TABLE new_table (
    id SERIAL PRIMARY KEY,
    nombre VARCHAR(255) NOT NULL
);

CREATE INDEX idx_new_table_nombre ON new_table(nombre);

# 3. Ejecutar app (Flyway corre automáticamente)
mvn -f app/pom.xml quarkus:dev
```

**⚠️ IMPORTANTE**: Nunca edites archivos migrados ya ejecutados. Flyway es inmutable.

---

## 🐛 Troubleshooting

### Compilación falla: "Cannot find symbol"
```bash
# Limpiar y reconstruir
mvn clean compile
```

### Base de datos no conecta
```bash
# Verificar que Docker está corriendo
docker-compose ps

# Si no está, levantarla
docker-compose up -d

# Ver logs
docker-compose logs aljawas-db

# Reset completo
docker-compose down -v
docker-compose up -d
```

### Hot reload no funciona
```bash
# Detener y reiniciar dev mode
Ctrl+C
mvn -f app/pom.xml quarkus:dev
```

### Puerto 5432 en uso
```bash
# Reset
docker-compose down
docker system prune -a
docker-compose up -d
```

### Migraciones no ejecutan
```bash
# Verificar que archivos están en:
ls -la app/src/main/resources/db/migration/

# Flyway ejecuta al startup automáticamente
# Si error persiste, check logs y reset BD
docker-compose down -v
docker-compose up -d
```

---

## 📦 Build para Producción

### JAR Nativo (Recomendado)

```bash
mvn clean package -Pnative
# Output: app/target/app-0.1.0-SNAPSHOT-runner
```

### Docker Image

```bash
mvn clean package -Dquarkus.container-image.build=true
```

---

## 🔗 Recursos Útiles

### Documentación
- [Quarkus Docs](https://quarkus.io/guides/)
- [Flyway Docs](https://flywaydb.org/)
- [PostgreSQL Docs](https://www.postgresql.org/docs/)
- [OAuth2 OIDC](https://quarkus.io/guides/security-oidc)
- [JWT](https://quarkus.io/guides/security-jwt)
- [OpenAPI/Swagger](https://quarkus.io/guides/openapi-swaggerui)

### Herramientas
- [Postman](https://www.postman.com/) - Testing de APIs
- [IntelliJ IDEA](https://www.jetbrains.com/idea/) - IDE
- [DBeaver](https://dbeaver.io/) - Database GUI
- [VS Code REST Client](https://marketplace.visualstudio.com/items?itemName=humao.rest-client)

---

## 🤝 Contribución

1. Lee [AGENTS.md](./AGENTS.md) para entender el workflow
2. Crea branch: `git checkout -b feature/tu-feature`
3. Implementa cambios + tests
4. Commit: `git commit -m "type: descripción"`
5. Push: `git push origin feature/tu-feature`
6. Crea Pull Request contra `develop`

---

## 📄 License

MIT License - Ver LICENSE file

---

## 📞 Contacto

- **Backend Repo**: https://github.com/rbnicodev/aljawas-backend
- **Frontend**: https://aljawas-a3504.web.app
- **Frontend Repo**: https://github.com/rbnicodev/reserva-app

---

**Última actualización**: 2026-11-20  
**Versión**: 0.1.0-MVP  
**Status**: ✅ Listo para desarrollo

---

## ✨ Próximos Pasos

Ver [docs/TODOS.md](./docs/TODOS.md) para:
- ✅ Fase 1.5 MVP (completado)
- 🔄 Fase 2: RBAC (en progreso)
- 📋 Fase 3-6: Planificadas

**Comienza con**: `docker-compose up -d` y `mvn -f app/pom.xml quarkus:dev`
