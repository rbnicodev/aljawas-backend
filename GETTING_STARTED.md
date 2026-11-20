# 🚀 Guía de Inicio Rápido - Aljawas Backend

Bienvenido al proyecto Aljawas Backend. Esta guía te ayudará a configurar y comenzar el desarrollo en minutos.

## 📋 Requisitos Previos

- **Java 25** (o superior)
- **Maven 3.9** (o superior)
- **Git**
- **PostgreSQL 15** (opcional, para base de datos)
- **VSCode** (recomendado)

### Verificar Instalaciones

```bash
# Verificar Java
java -version

# Verificar Maven
mvn -version

# Verificar Git
git --version
```

## ⚡ Inicio Rápido (5 minutos)

### 1. Clonar y Acceder al Proyecto

```bash
git clone https://github.com/aljawas/aljawas-backend.git
cd aljawas-backend
```

### 2. Ejecutar Setup Inicial

```bash
# Hacer script ejecutable (solo Linux/Mac)
chmod +x setup.sh

# Ejecutar setup
./setup.sh
```

O si prefieres usar Make:

```bash
make setup
```

### 3. Iniciar el Servidor

```bash
make dev
```

O manualmente:

```bash
cd app
mvn quarkus:dev
```

¡Listo! El servidor está en `http://localhost:8080`

## 📁 Estructura del Proyecto

```
aljawas-backend/
├── shared/              # Código compartido
├── auth/                # Autenticación
├── users/               # Gestión de usuarios
├── menus/               # Gestión de menús
├── reservations/        # Reservas
├── news/                # Noticias
├── payments/            # Pagos
├── app/                 # Aplicación principal
├── pom.xml              # POM principal
├── README.md            # Documentación
└── Makefile             # Comandos útiles
```

## 🔧 Configuración

### Variables de Entorno

Crear archivo `.env` a partir del template:

```bash
cp .env.example .env
```

Editar `.env` con tus valores:

```bash
# Base de datos
QUARKUS_DATASOURCE_JDBC_URL=jdbc:postgresql://localhost:5432/aljawas
QUARKUS_DATASOURCE_USERNAME=tu_usuario
QUARKUS_DATASOURCE_PASSWORD=tu_contraseña
```

### Base de Datos

```bash
# Crear base de datos PostgreSQL
createdb aljawas

# Las tablas se crean automáticamente en desarrollo
```

## 📚 Comandos Frecuentes

### Compilación

```bash
# Compilar sin tests
make build

# Compilar y ejecutar tests
make check

# Instalar dependencias y compilar
make install
```

### Desarrollo

```bash
# Ejecutar en modo desarrollo (hot reload)
make dev

# Ejecutar con debugging remoto (puerto 5005)
make dev-debug

# Ver logs
make logs
```

### Testing

```bash
# Tests unitarios
make test

# Tests de integración
make test-integration
```

### Producción

```bash
# Compilar para producción
make prod

# Generar documentación
make docs
```

### Otros

```bash
# Limpiar artifacts
make clean

# Ver todos los comandos
make help
```

## 🌳 Git Workflow

### Crear Feature

```bash
# Actualizar develop
git checkout develop
git pull

# Crear feature branch
git checkout -b feature/nombre-feature

# Hacer cambios y commits
git add .
git commit -m "feat(modulo): descripción"
```

### Tipos de Commits

- `feat`: Nueva característica
- `fix`: Corrección de bug
- `docs`: Documentación
- `test`: Tests
- `refactor`: Refactorización
- `perf`: Rendimiento
- `chore`: Otros cambios

Ejemplo:

```bash
git commit -m "feat(users): agregar endpoint para obtener perfil"
git commit -m "fix(auth): corregir validación de token"
```

### Crear Pull Request

```bash
# Push a tu fork
git push origin feature/nombre-feature

# Crear PR en GitHub hacia 'develop'
# Incluir descripción clara del cambio
```

## 📝 Endpoints Disponibles

### Health Check

```bash
# Quarkus health
curl http://localhost:8080/health

# Liveness probe
curl http://localhost:8080/q/health/live

# Readiness probe
curl http://localhost:8080/q/health/ready
```

### Módulos

```bash
# Auth
curl http://localhost:8080/auth/health

# Users
curl http://localhost:8080/users/health

# Menus
curl http://localhost:8080/menus/health

# Reservations
curl http://localhost:8080/reservations/health

# News
curl http://localhost:8080/news/health

# Payments
curl http://localhost:8080/payments/health
```

## 🐛 Debugging

### VSCode

1. Instalar extensión "Debugger for Java"
2. Ejecutar: `make dev-debug`
3. F5 en VSCode para attachar debugger
4. Breakpoints funcionan automáticamente

### Logs

```bash
# Seguir logs en tiempo real
make logs

# O en desarrollo (Ctrl+C para salir)
tail -f logs/quarkus.log
```

## 🧪 Testing

### Escribir Tests

```java
@QuarkusTest
class UserServiceTest {
    @Inject
    UserService userService;
    
    @Test
    void shouldGetUser() {
        // Test
    }
}
```

### Ejecutar Tests

```bash
# Tests unitarios
make test

# Tests específicos
mvn test -Dtest=UserServiceTest

# Con cobertura
make coverage
```

## 📦 Crear Imagen Docker

```bash
# Compilar imagen
make docker-build

# Ejecutar contenedor
make docker-run
```

## 🆘 Troubleshooting

### Problema: "Port 8080 already in use"

```bash
# Cambiar puerto en .env
QUARKUS_HTTP_PORT=8081

# O matar proceso existente
lsof -i :8080
kill -9 <PID>
```

### Problema: "Database connection failed"

```bash
# Verificar PostgreSQL está corriendo
pg_isready

# Verificar credenciales en .env
psql -U postgres -d aljawas -c "SELECT 1"
```

### Problema: "Java version not supported"

```bash
# Verificar versión de Java
java -version

# Debe ser Java 25 o superior
# Instalar con SDKMAN si es necesario
sdk install java 25.0.5-tem
```

### Problema: "mvn: command not found"

```bash
# Instalar Maven o agregar a PATH
# SDKMAN
sdk install maven

# Verificar
mvn -version
```

## 📚 Recursos Adicionales

- [README.md](README.md) - Documentación general
- [CONTRIBUTING.md](CONTRIBUTING.md) - Guía de contribución
- [CHANGELOG.md](CHANGELOG.md) - Historial de cambios
- [Documentación Quarkus](https://quarkus.io/guides/)
- [Jakarta REST Docs](https://jakarta.ee/specifications/rest/)

## 🎯 Próximos Pasos

1. ✅ Leer esta guía
2. ✅ Ejecutar `make setup`
3. ✅ Crear archivo `.env`
4. ✅ Ejecutar `make dev`
5. ⬜ Crear feature branch
6. ⬜ Implementar primera feature
7. ⬜ Crear Pull Request
8. ⬜ ¡Celebrar! 🎉

## 💬 Ayuda

- 📧 Email: dev@aljawas.local
- 💬 Discussions: GitHub Discussions
- 🐛 Issues: Reportar bugs en GitHub

---

**¡Bienvenido al equipo Aljawas! Feliz desarrollo 🚀**
