# Aljawas Backend

Backend para la aplicación Aljawas - Plataforma de Gestión de Restaurantes

## 📋 Descripción

Aljawas es una plataforma moderna construida con **Quarkus** y **Java 25** que proporciona una arquitectura de microservicios para la gestión integral de restaurantes.

### Características Principales

- 🔐 **Autenticación**: Módulo de autenticación con OIDC
- 👥 **Gestión de Usuarios**: Administración de usuarios y roles
- 📋 **Menús**: Sistema de gestión de menús y platos
- 📅 **Reservas**: Gestión de reservas
- 📰 **Noticias**: Sistema de noticias y eventos
- 💳 **Pagos**: Integración de pagos
- 📦 **Código Compartido**: Utilidades y modelos reutilizables

## 🏗️ Arquitectura

```
aljawas-backend/
├── shared/              # Código compartido entre módulos
├── auth/                # Autenticación y autorización
├── users/               # Gestión de usuarios
├── menus/               # Gestión de menús
├── reservations/        # Gestión de reservas
├── news/                # Gestión de noticias
├── payments/            # Gestión de pagos
└── app/                 # Aplicación principal (orquestador)
```

## 🛠️ Tecnologías

- **Framework**: Quarkus 3.31.2
- **Lenguaje**: Java 25
- **Build**: Apache Maven 3.9+
- **Base de Datos**: PostgreSQL 15+
- **Logging**: JBoss LogManager
- **Testing**: JUnit 5
- **API**: Jakarta REST / JAX-RS

## 🚀 Requisitos Previos

- Java 25 (via SDKMAN o instalación manual)
- Maven 3.9+
- PostgreSQL 15+ (para base de datos)
- Git

## 📦 Instalación y Desarrollo

### 1. Clonar el Repositorio

```bash
git clone https://github.com/[usuario]/aljawas-backend.git
cd aljawas-backend
```

### 2. Compilar el Proyecto

```bash
mvn clean install -DskipTests
```

### 3. Ejecutar en Desarrollo

```bash
cd app
mvn quarkus:dev
```

La aplicación estará disponible en `http://localhost:8080`

### 4. Configurar Base de Datos

Crear base de datos PostgreSQL:

```bash
createdb aljawas
```

Actualizar credenciales en `app/src/main/resources/application.properties`:

```properties
quarkus.datasource.jdbc.url=jdbc:postgresql://localhost:5432/aljawas
quarkus.datasource.username=tu_usuario
quarkus.datasource.password=tu_contraseña
```

## 📝 Configuración

### application.properties

Archivo principal de configuración: `app/src/main/resources/application.properties`

**Variables de entorno importantes:**

```bash
# Base de Datos
QUARKUS_DATASOURCE_JDBC_URL=jdbc:postgresql://localhost:5432/aljawas
QUARKUS_DATASOURCE_USERNAME=postgres
QUARKUS_DATASOURCE_PASSWORD=postgres

# OIDC (Autenticación)
QUARKUS_OIDC_AUTH_SERVER_URL=https://tu-auth-server.com
QUARKUS_OIDC_CLIENT_ID=tu-client-id
QUARKUS_OIDC_CLIENT_SECRET=tu-client-secret

# Puerto
QUARKUS_HTTP_PORT=8080
```

## 🧪 Testing

Ejecutar tests unitarios:

```bash
mvn test
```

Ejecutar tests de integración:

```bash
mvn verify
```

## 📚 Endpoints

### Endpoints de Salud

- `GET /health` - Health check de Quarkus
- `GET /q/health/ready` - Readiness probe
- `GET /q/health/live` - Liveness probe

### Endpoints por Módulo

- **Auth**: `GET /auth/health`
- **Users**: `GET /users/health`
- **Menus**: `GET /menus/health`
- **Reservations**: `GET /reservations/health`
- **News**: `GET /news/health`
- **Payments**: `GET /payments/health`

## 🔧 Desarrollo

### Estructura de Ramas

```
main/           ← Producción
  ├── develop/  ← Integración
  │   ├── feature/feature-name
  │   ├── bugfix/bug-name
  │   └── hotfix/hotfix-name
  └── staging/  ← Pre-producción
```

### Convenciones de Commits

Usamos [Conventional Commits](https://www.conventionalcommits.org/):

```
feat: descripción de la nueva característica
fix: descripción de la corrección
docs: cambios en documentación
style: cambios sin afectar lógica (formato, etc)
refactor: cambios en código sin añadir features
perf: mejoras de rendimiento
test: añadir o actualizar tests
chore: cambios en build, deps, etc
```

Ejemplo:

```bash
git commit -m "feat(auth): agregar login con OIDC"
git commit -m "fix(users): corregir validación de email"
```

## 📋 Checklist de Desarrollo

- [ ] Fork del repositorio
- [ ] Crear rama `develop` a partir de `main`
- [ ] Crear rama de feature a partir de `develop`
- [ ] Implementar cambios
- [ ] Escribir tests unitarios
- [ ] Ejecutar `mvn clean verify`
- [ ] Crear Pull Request a `develop`
- [ ] Code review
- [ ] Merge a `develop`
- [ ] PR de `develop` a `main`

## 🤝 Contribuir

Ver [CONTRIBUTING.md](CONTRIBUTING.md) para más información.

## 📄 Licencia

Proyecto privado de Aljawas. Todos los derechos reservados.

## 📧 Contacto

Para preguntas o sugerencias, contactar al equipo de desarrollo.

## 🔗 Enlaces Útiles

- [Documentación de Quarkus](https://quarkus.io/guides/)
- [Jakarta REST Specification](https://jakarta.ee/specifications/rest/)
- [PostgreSQL Documentation](https://www.postgresql.org/docs/)

---

**Última actualización:** Noviembre 2026
