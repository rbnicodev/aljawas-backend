# Aljawas Backend

[![CI](https://github.com/rbnicodev/aljawas-backend/actions/workflows/ci.yml/badge.svg?branch=develop)](https://github.com/rbnicodev/aljawas-backend/actions/workflows/ci.yml)

API REST para la gestión de locales de ocio (peñas, sociedades gastronómicas): socios, reservas de días,
reservas de mesa por turnos con sus menús, tablón de noticias y tesorería (cuotas, cargos, cobros, gastos y cuentas). Cada local es un
inquilino aislado; un usuario *god* administra la plataforma sin ver los datos de los socios.

**Stack:** Java 25 · Quarkus 3 · PostgreSQL 15 · Flyway · JWT RS256 · OAuth (Google, Facebook, Apple).

## Demo

https://aljawas-a3504.web.app: una peña inventada para probar la app. Se entra con el botón «Entrar como socio» o
«Entrar como junta», o con estas credenciales:

| Cuenta | Email | Contraseña |
|---|---|---|
| Socio | `socio@demo` | `demo` |
| Junta (todas las funciones) | `junta@demo` | `demo` |

Cada entrada crea una peña con datos de ejemplo solo para quien entra; a la hora se borra entera. No se envían
correos. Es una instalación aparte, con su propia base de datos: las credenciales no sirven en la app real.

## Documentación

| Documento | Para qué |
|---|---|
| [AGENTS.md](AGENTS.md) | Cómo se trabaja en el repo: Git Flow, commits, patrones de código, tests. **Leer primero.** |
| [docs/API.md](docs/API.md) | Contrato de la API: formato de respuesta, autenticación, paginación y códigos de error |
| [docs/ARQUITECTURA.md](docs/ARQUITECTURA.md) | Módulos, modelo de permisos, aislamiento por local, migraciones |
| [docs/DESPLIEGUE.md](docs/DESPLIEGUE.md) | Producción gratis y siempre encendida: Oracle Cloud + Firebase, copias de seguridad y CD |
| [docs/OAUTH.md](docs/OAUTH.md) | Configurar y probar el login con Google, Facebook y Apple |
| [docs/TODOS.md](docs/TODOS.md) | Estado del proyecto y trabajo pendiente por prioridad |
| [docs/FRONTEND_ANALYSIS.md](docs/FRONTEND_ANALYSIS.md) | Pantallas y requisitos del frontend |

El detalle de cada endpoint (parámetros, esquemas, permisos) está en el OpenAPI que publica el backend:
`/openapi.json` y `/swagger-ui`.

## Arranque en local

Requisitos: JDK 25, Maven 3.9+, Docker y OpenSSL.

```bash
./dev-start.sh
```

El script:

1. Levanta PostgreSQL (y pgAdmin) con `docker compose` y crea la BBDD de tests `aljawas_test` si no existe.
2. Genera las claves JWT en `~/.config/aljawas/jwt/` la primera vez.
3. Arranca Quarkus en modo dev con recarga en caliente. Flyway aplica las migraciones al arrancar.

Una vez arrancado:

| URL | Qué |
|---|---|
| http://localhost:8080/swagger-ui | Explorador de la API |
| http://localhost:8080/openapi.json | Contrato OpenAPI |
| http://localhost:8080/q/health | Health check (`/q/health/live`, `/q/health/ready`) |
| http://localhost:5050 | pgAdmin (`admin@aljawas.local` / `admin`) |

Otros scripts:

- `./dev-stop.sh` para la BBDD (conserva los datos).
- `./dev-reset.sh` borra los volúmenes y empieza con una BBDD vacía.

### Configuración

Todo tiene un valor por defecto válido para desarrollo. Para cambiarlo (SMTP, OAuth, CORS, proxy…), usa
variables de entorno. Están documentadas en [.env.example](.env.example).

## Tests

```bash
mvn verify                      # todo el proyecto
mvn -pl users -am verify        # un módulo y lo que necesita
```

- Los módulos usan H2 en memoria.
- `app` usa la BBDD PostgreSQL `aljawas_test`, que Flyway limpia y migra en cada ejecución, así que nunca
  toca la de desarrollo.
- El CI de GitHub Actions ejecuta `mvn verify` en cada push a `develop`/`master` y en cada PR.

## Estructura

```
app/            Aplicación Quarkus: configuración, migraciones Flyway, filtro OpenAPI, tests de integración
shared/         ApiResponse, ApiException y mappers de error, paginación, utilidades de tokens
auth/           JWT, refresh tokens, login con contraseña y OAuth, @Secure y JwtFilter
mail/           Envío de emails (SMTP)
notificaciones/ Notificaciones push
users/          Usuarios y perfiles
locales/        Alta y gestión de locales (solo god)
parametros/     Parámetros configurables por local
reservations/   Reservas de días
mesas/          Reservas de mesa por turnos, menús y aforo
news/           Tablón de noticias
adjuntos/       Archivos subidos (justificantes, imágenes)
payments/       Tesorería (cuentas, movimientos, cuotas)
```

## Repositorios relacionados

- Frontend (prototipo sin backend, pendiente de rehacer sobre esta API): https://github.com/rbnicodev/reserva-app
