# 📌 Referencia Rápida - Aljawas Backend

Guía rápida de comandos y procedimientos más usados.

## 🚀 Iniciar Servidor

```bash
make dev
```

Acceder en: `http://localhost:8080`

## 📝 Crear Feature

```bash
# Crear rama
git checkout -b feature/nombre-feature

# Hacer cambios...

# Compilar y verificar
make check

# Commit
git add .
git commit -m "feat(modulo): descripción"

# Push
git push origin feature/nombre-feature
```

## 🧪 Ejecutar Tests

```bash
# Tests unitarios
make test

# Tests de integración
make test-integration

# Cobertura
make coverage
```

## 🔨 Compilar

```bash
# Compilar sin tests
make build

# Compilar + instalar dependencias
make install

# Verificación completa (compile + test)
make check
```

## 📦 Producción

```bash
# Compilar para producción
make prod

# Generar imagen Docker
make docker-build

# Ejecutar contenedor
make docker-run
```

## 🧹 Limpiar

```bash
# Eliminar artifacts
make clean

# Reset hard (cuidado!)
git reset --hard
```

## 📚 Documentación

```bash
# Generar JavaDoc
make docs

# Ver en: target/site/apidocs/index.html
```

## 🐛 Debugging

```bash
# Con debugging remoto (puerto 5005)
make dev-debug

# Desde VSCode: F5 para attachar
```

## 📊 Git

```bash
# Ver estado
make git-status

# Ver últimos commits
make git-log

# Ver todas las ramas
git branch -a

# Ver cambios no staged
git diff

# Ver cambios staged
git diff --cached
```

## 🆘 Troubleshooting

### Puerto 8080 en uso
```bash
lsof -i :8080
kill -9 <PID>
# O cambiar puerto en .env
```

### Base de datos no conecta
```bash
# Verificar PostgreSQL
pg_isready

# Crear base de datos
createdb aljawas

# Verificar conexión
psql -U postgres -d aljawas -c "SELECT 1"
```

### Maven not found
```bash
# SDKMAN
sdk install maven

# Verificar
mvn -version
```

## 📋 Tipos de Commits

| Tipo | Uso | Ejemplo |
|------|-----|---------|
| `feat` | Nueva característica | `feat(users): agregar login` |
| `fix` | Corrección de bug | `fix(auth): corregir token` |
| `docs` | Documentación | `docs: actualizar README` |
| `test` | Tests | `test(users): agregar tests` |
| `refactor` | Refactorización | `refactor: optimizar queries` |
| `perf` | Rendimiento | `perf: cachear resultados` |
| `chore` | Otros | `chore: actualizar deps` |

## 🔑 Endpoints Principales

```
GET /health                    Quarkus health
GET /q/health/live             Liveness probe
GET /q/health/ready            Readiness probe

GET /auth/health               Auth module
GET /users/health              Users module
GET /menus/health              Menus module
GET /reservations/health       Reservations module
GET /news/health               News module
GET /payments/health           Payments module
```

## 🎯 Workflow Rápido

```bash
# 1. Actualizar develop
git checkout develop
git pull origin develop

# 2. Crear feature
git checkout -b feature/mi-feature

# 3. Hacer cambios
# ... editar código ...

# 4. Verificar
make check

# 5. Commit y push
git add .
git commit -m "feat(modulo): descripción"
git push origin feature/mi-feature

# 6. Crear PR en GitHub (develop ← feature/mi-feature)
```

## 📂 Estructura de Directorios

```
aljawas-backend/
├── shared/              Código compartido
│   ├── pom.xml
│   └── src/main/java/com/aljawas/backend/shared/
├── auth/                Autenticación
│   ├── pom.xml
│   └── src/main/java/com/aljawas/backend/auth/
├── users/               Usuarios
├── menus/               Menús
├── reservations/        Reservas
├── news/                Noticias
├── payments/            Pagos
└── app/                 Aplicación principal
    ├── pom.xml
    ├── src/main/java/
    └── src/main/resources/application.properties
```

## 🔧 Variables de Entorno Importantes

```properties
QUARKUS_HTTP_PORT=8080
QUARKUS_DATASOURCE_JDBC_URL=jdbc:postgresql://localhost:5432/aljawas
QUARKUS_DATASOURCE_USERNAME=postgres
QUARKUS_DATASOURCE_PASSWORD=postgres
QUARKUS_LOG_LEVEL=INFO
```

## 💡 Tips

- **Hot Reload**: Con `make dev`, los cambios se recargan automáticamente
- **Quick Build**: Usa `make build` sin tests para verificación rápida
- **Git Messages**: Usa la plantilla con `git commit` (configurado en setup)
- **IDE**: VSCode está preconfigurado en `.vscode/settings.json`
- **Logs**: Usa `make logs` para seguir logs en tiempo real

## ❓ Ayuda

```bash
# Ver todos los comandos
make help

# Leer documentación completa
cat GETTING_STARTED.md

# Ver proyecto iniciado
cat PROYECTO_INICIADO.md
```

---

**Versión**: 1.0  
**Última actualización**: 20 de Noviembre de 2026
