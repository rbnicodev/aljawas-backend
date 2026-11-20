# AGENTS.md - Workflow de Desarrollo Aljawas Backend

## 📋 Propósito

Este documento define el workflow y convenciones de desarrollo para mantener consistencia y facilitar la colaboración en este proyecto. Es especialmente útil si retomas el proyecto desde otro PC o si se une otro desarrollador.

---

## 🎯 Estructura del Proyecto

```
aljawas-backend/
├── pom.xml                          # Parent POM (versiones, dependencias comunes)
├── app/                             # Módulo raíz con configuración app
│   ├── pom.xml
│   └── src/main/resources/
│       ├── application.properties    # Config Quarkus
│       └── db/migration/            # Flyway migrations (V1, V2, ...)
├── users/                           # Módulo de usuarios
├── auth/                            # Módulo de autenticación
├── reservations/                    # Módulo de reservas diarias
├── news/                            # Módulo de noticias/boletín
├── menus/                           # Módulo de menús
├── payments/                        # Módulo de pagos
└── docs/
    ├── TODOS.md                     # Checklist de features
    ├── FRONTEND_ANALYSIS.md         # Análisis de requisitos frontend
    └── API_CONTRACTS.md             # Especificación de APIs
```

---

## 🔧 Setup Inicial

### Requisitos
- **Java 17+** (Quarkus 3.x requiere 17+)
- **Maven 3.8+**
- **Git**
- **PostgreSQL 12+** (o Docker)
- **Docker** (opcional pero recomendado)

### Pasos de Setup

```bash
# 1. Clonar repositorio
git clone <repo-url>
cd aljawas-backend

# 2. Verificar compilación
mvn clean compile

# 3. Iniciar PostgreSQL (con Docker - recomendado)
docker run --name aljawas-db -e POSTGRES_PASSWORD=password -p 5432:5432 -d postgres:15

# 4. Configurar conexión en app/src/main/resources/application.properties
# Cambiar credenciales según tu setup

# 5. Ejecutar en dev mode
mvn -f app/pom.xml quarkus:dev

# 6. App disponible en http://localhost:8080
```

---

## 📂 Patrón de Implementación

### Patrón Entity → Service → Resource (DTO)

Cada módulo sigue este patrón para consistencia:

```
src/main/java/com/aljawas/backend/{modulo}/
├── model/
│   └── {Entity}.java               # Entidad JPA con validaciones
├── service/
│   └── {Entity}Service.java        # Lógica de negocio
├── resource/
│   └── {Entity}Resource.java       # Endpoints REST (@Path, @GET, @POST, etc)
└── dto/
    ├── Create{Entity}Dto.java      # DTO para creación
    └── {Entity}ResponseDto.java    # DTO para respuesta
```

### Ejemplo: Implementar nuevo módulo

```bash
# 1. Crear estructura de carpetas en nuevo módulo
mkdir -p my-module/src/main/java/com/aljawas/backend/mymodule/{model,service,dto}
mkdir -p my-module/src/test/java/com/aljawas/backend/mymodule

# 2. Crear pom.xml con dependencias base
# (copiar desde otro módulo y ajustar)

# 3. Crear Entidad (model)
# - Usar @Entity, @Table
# - Mapeos con @OneToMany, @ManyToOne
# - Validaciones con @NotNull, @NotBlank, @Positive, etc
# - Constructor sin args requerido (JPA)

# 4. Crear Service (service)
# - @ApplicationScoped
# - @Transactional para mutaciones
# - Lógica de validación
# - Conversión a DTOs

# 5. Crear Resource (resource)
# - @Path("/api/mymodule")
# - Métodos @GET, @POST, @PUT, @DELETE
# - Usar SecurityContext para usuario actual
# - Responder con ApiResponse

# 6. Crear Flyway migration (app/src/main/resources/db/migration/)
# - Archivo: V{N}__description.sql
# - CREATE TABLE con constraints
# - CREATE INDEX para performance

# 7. Crear DTOs (dto)
# - Usar @NotNull, @NotBlank en inputs
# - Response DTO con solo campos necesarios
# - No exponer entidades directamente

# 8. Crear Tests (test)
# - Mockear dependencias
# - Verificar validaciones
# - Testear casos de error
```

---

## 🌳 Estrategia de Ramas

### Rama Principal
- **main**: Producción (releases estables, tags anotados)
- **develop**: Desarrollo (integración de features)

### Ramas de Feature
```bash
# Crear feature branch
git checkout develop
git pull origin develop
git checkout -b feature/nombre-descriptivo

# Trabajar en la rama...
git commit -m "type: descripción

Cambios específicos
- Punto 1
- Punto 2"

# Pushear
git push origin feature/nombre-descriptivo

# Crear PR contra develop
# (en GitHub, GitLab, etc)

# Después de merge, eliminar rama
git branch -d feature/nombre-descriptivo
git push origin --delete feature/nombre-descriptivo
```

### Convención de Commits

```
type(scope): subject

body (opcional, detalles)

Co-authored-by: Copilot <223556219+Copilot@users.noreply.github.com>
```

**Types**: `feat`, `fix`, `docs`, `style`, `refactor`, `test`, `chore`

**Ejemplos**:
```
feat(payments): implement balance calculation endpoint
fix(auth): handle expired token properly
docs(api): add endpoint specifications
test(reservations): add conflict detection tests
```

---

## 🗄️ Database (Flyway)

### Versionamiento Automático

Las migraciones SQL están en:
```
app/src/main/resources/db/migration/
├── V1__init.sql            # Schema base
├── V2__add_oauth.sql
├── V3__usuario_fields.sql
├── V4__add_reservas_day.sql
├── V5__add_noticias.sql
├── V6__add_menus.sql
└── V7__add_pagos.sql
```

**Reglas**:
1. Formato: `V{NUMBER}__{description}.sql`
2. Numbers son secuenciales (V8, V9, V10, ...)
3. Flyway ejecuta automáticamente al startup
4. **NUNCA** modifiques archivos migrados ya ejecutados
5. Para cambios: crear nuevo archivo de migración

### Crear nueva migración

```bash
# 1. Crear archivo
touch app/src/main/resources/db/migration/V8__my_changes.sql

# 2. Escribir SQL
-- Comentario descriptivo
CREATE TABLE new_table (
    id SERIAL PRIMARY KEY,
    nombre VARCHAR(255) NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_new_table_nombre ON new_table(nombre);

# 3. Compilar (Flyway se ejecuta automáticamente)
mvn clean compile
```

### Schema Actual

**Tablas Principales**:
- `locales` - Locales de ocio (tenants)
- `usuarios` - Users con 1:1 a un local
- `roles` - Defined roles (Usuario, Tesorero, Noticias, Menús, Administrador)
- `perfiles` - Perfiles que agrupan roles (1:N)
- `oauth_tokens` - Tokens OAuth y refresh tokens
- `reservas_day` - Reservas por días
- `noticias` - News/Bulletin board
- `menus` - Menú items
- `pagos` - Payment transactions

---

## 🔐 Autenticación & Autorización

### OAuth2 & JWT

**Flujo**:
1. Usuario hace click en "Login with Google/Facebook/Apple"
2. Frontend redirige a `/callback?code=...`
3. Backend intercambia code por ID token + access token
4. Guardamos tokens en BD (oauth_tokens)
5. Generamos JWT interno con claims: `sub`, `roles`, `local_id`, `exp`
6. Frontend guarda JWT en localStorage
7. Requests posteriores usan JWT en header `Authorization: Bearer {jwt}`

### Proteger Endpoints

**Actual** (sin anotación):
```java
@GET
@Path("/api/users")
@Authenticated  // Requiere JWT válido
public ApiResponse<List<UsuarioResponseDto>> listUsers() {
    // lógica...
}
```

**TODO - Con @RequiresRole**:
```java
@GET
@Path("/api/payments")
@RequiresRole({TESORERO, ADMINISTRADOR, GOD})
public ApiResponse<List<PagoResponseDto>> listPayments() {
    // Solo usuarios con estos roles pueden acceder
}
```

---

## 🧪 Testing

### Estructura de Tests

```
{modulo}/src/test/java/com/aljawas/backend/{modulo}/
├── {Entity}ServiceTest.java      # Tests del service
├── {Entity}ResourceTest.java     # Tests del resource (mocked)
└── {Entity}IntegrationTest.java  # Tests integrados (opcional)
```

### Convención de Tests

```java
@QuarkusTest
class UsuarioResourceTest {
    
    @Test
    void testListUsers_Success() {
        // Given
        
        // When
        Response response = given()
            .when().get("/api/users")
            .then().statusCode(200)
            .extract().response();
        
        // Then
        List<UsuarioResponseDto> users = response.jsonPath()
            .getList("data", UsuarioResponseDto.class);
        assertThat(users).isNotEmpty();
    }
    
    @Test
    void testCreateUser_ValidationError() {
        // Given
        CreateUsuarioDto invalidUser = new CreateUsuarioDto();
        // nombre es null, debe fallar
        
        // When/Then
        given()
            .contentType(ContentType.JSON)
            .body(invalidUser)
            .when().post("/api/users")
            .then().statusCode(400);
    }
}
```

### Ejecutar Tests

```bash
# Tests del módulo específico
mvn -f {modulo}/pom.xml test

# Todos los tests
mvn test

# Con cobertura
mvn test jacoco:report
```

---

## 🚀 Desarrollo Local

### Modo Dev (Quarkus Dev Mode)

```bash
# Terminal 1: PostgreSQL
docker run --name aljawas-db -e POSTGRES_PASSWORD=password -p 5432:5432 postgres:15

# Terminal 2: Backend (Dev mode con hot reload)
mvn -f app/pom.xml quarkus:dev

# La app está en http://localhost:8080
# Cambios en código se recargan automáticamente

# Endpoints disponibles:
# - GET  /api/users
# - GET  /api/users/{id}
# - GET  /api/reservations/day
# - POST /api/reservations/day
# - etc (ver TODOS.md)
```

### Verificación Rápida

```bash
# En otra terminal, una vez que la app esté lista

# Listar usuarios (requiere JWT válido en header)
curl -H "Authorization: Bearer {token}" http://localhost:8080/api/users

# Health check
curl http://localhost:8080/q/health
```

---

## 📋 Checklist para Nuevas Features

```
□ Crear rama feature/{name} desde develop
□ Implementar entidad en model/
□ Implementar service con lógica
□ Crear DTOs (Create y Response)
□ Implementar resource con endpoints
□ Crear Flyway migration si necesario
□ Escribir tests unitarios
□ Compilar sin errores: mvn clean compile
□ Tests pasan: mvn test
□ Hacer commit con mensaje descriptivo
□ Push a rama
□ Crear PR contra develop
□ Code review y merge
□ Eliminar rama local y remota
□ Actualizar TODOS.md
```

---

## 🔍 Troubleshooting

### Compilación falla: "Cannot find symbol"
```bash
# Limpiar y reconstruir
mvn clean
mvn compile
# Si persiste, revisar imports en archivos nuevos
```

### Tests fallan
```bash
# Asegurar PostgreSQL está corriendo
docker ps | grep postgres

# Limpiar BD
docker exec aljawas-db psql -U postgres -c "DROP DATABASE aljawas; CREATE DATABASE aljawas;"

# Reejecutar tests
mvn test
```

### Hot reload no funciona en dev mode
```bash
# Detener y reiniciar
Ctrl+C en la terminal de dev
mvn -f app/pom.xml quarkus:dev
```

---

## 📚 Referencias Útiles

- **Quarkus Docs**: https://quarkus.io/guides/
- **Flyway**: https://flywaydb.org/
- **OAuth2 OIDC**: https://quarkus.io/guides/security-oidc
- **JWT**: https://quarkus.io/guides/security-jwt
- **Jakarta JPA**: https://jakarta.ee/specifications/persistence/

---

## 👥 Colaboración

Si otro desarrollador se suma:

1. **Sincronización**: `git pull origin develop` antes de empezar
2. **Comunicación**: Avisar en qué feature/rama estás trabajando
3. **Merge conflicts**: Resolver colaborativamente, mantener historia clara
4. **Code review**: Revisar PRs antes de mergear
5. **Testing**: Asegurar que tests pasan antes de mergear

---

## 📝 Notas Finales

- Este proyecto usa **Spanish domain language** (usuario, noticia, pago) para mantener consistencia con el frontend original
- **Validaciones** están en DTOs (Jakarta annotations) y en Service
- **Respuestas API** siguen patrón: `{ success: bool, data: T, message: string }`
- **Migraciones** son **immutable** - nunca editar versiones ya ejecutadas
- **Tests** son obligatorios para nuevas features

---

**Última actualización**: 2026-11-20  
**Versión**: 1.0.0-MVP
