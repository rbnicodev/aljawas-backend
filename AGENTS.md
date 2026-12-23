# AGENTS.md - Cómo se trabaja en este repositorio

Normas para cualquier persona o agente que continúe el desarrollo. El estado del proyecto y lo pendiente
están en [docs/TODOS.md](docs/TODOS.md); la arquitectura, en [docs/ARQUITECTURA.md](docs/ARQUITECTURA.md).

---

## Git Flow (obligatorio)

**Nunca se hace commit directo en `master` ni en `develop`.**

| Rama | Sale de | Se mergea en |
|---|---|---|
| `feature/<nombre>` | `develop` | `develop` |
| `bugfix/<nombre>` | `develop` | `develop` |
| `release/X.Y.Z` | `develop` | `master` (con tag anotado `vX.Y.Z`) y `develop` |
| `hotfix/<nombre>` | `master` | `master` (con tag) y `develop` |

- Los merges se hacen siempre con `--no-ff`, para conservar la historia de cada rama.
- La rama se borra después del merge.
- El CI (GitHub Actions) tiene que estar en verde.

```bash
git checkout develop && git pull origin develop
git checkout -b feature/mi-cambio
# ... commits ...
git checkout develop
git merge --no-ff feature/mi-cambio -m "Merge feature/mi-cambio: resumen"
git branch -d feature/mi-cambio
git push origin develop
```

### Commits

Formato [Conventional Commits](https://www.conventionalcommits.org/):

```
type(scope): resumen en imperativo

- Detalle 1
- Detalle 2
```

- `type`: `feat`, `fix`, `refactor`, `test`, `docs`, `chore`, `ci`, `perf`, `style`.
- `scope`: módulo o área (`auth`, `mesas`, `api`, `db`…).
- Si el commit lo hace un asistente de IA, se añade al final su línea `Co-Authored-By`.

---

## Patrones de código

### Recursos REST

- **Devuelven `ApiResponse<T>` con el tipo concreto**, nunca `jakarta.ws.rs.core.Response`. Así el OpenAPI
  documenta el esquema de `data`, y el frontend genera su cliente a partir de él.
- Única excepción: las descargas de archivos (`GET /api/adjuntos/{id}`) devuelven `Response` con el contenido y su
  tipo MIME; `ContratoOpenApiTest` admite respuestas que no son JSON.
- Las altas llevan `@ResponseStatus(201)`; las operaciones sin datos que devolver son `void` (204).
- **Errores: se lanza `ApiException`** (o la excepción del módulo, que extiende de ella) con un código
  estable en mayúsculas y en español (`FUERA_DE_PLAZO`). No se traducen con try/catch: los mappers de
  `shared/error` generan la respuesta. Si el código es nuevo, se añade a la tabla de `docs/API.md`.
- **Seguridad: `@Secure(permissions = {…})`** con constantes de `auth/.../annotation/Permisos.java`. Basta con
  tener uno de los permisos. `@Secure` sin permisos exige solo estar autenticado, y `@Secure(godOnly = true)` es
  solo para god. **El god no accede a los datos de los socios**: solo pasa donde se le abre con `godOnly` o
  `god = true`, y `PlataformaTest` lista todo lo que tiene abierto.
- **Aislamiento por local:** un usuario no god opera siempre sobre el `local_id` de su token. Un recurso de
  otro local responde **404**, no 403.
- Los listados que pueden crecer se paginan con `PeticionPagina` / `ConsultaPaginada` (`shared/paginacion`) y
  `ApiResponse.paginada`.

### Capas

```
<modulo>/src/main/java/com/aljawas/backend/<modulo>/
├── <Modulo>Resource.java   # endpoints: valida acceso y delega
├── service/                # lógica de negocio, @Transactional en las mutaciones
├── model/                  # entidades JPA
└── dto/                    # entrada (con Bean Validation) y salida; nunca se exponen entidades
```

### Base de datos

- Migraciones Flyway en `app/src/main/resources/db/migration`, con numeración correlativa:
  `V<N>__descripcion.sql`. La última está anotada en `docs/TODOS.md`.
- **Una migración ya aplicada no se modifica nunca**: los cambios van en una nueva.
- Un permiso nuevo se crea en una migración y se concede por nombre de rol (`WHERE r.nombre IN (...)`).
  Así llega al rol global y a sus copias en cada local.
- Un ajuste de toda la plataforma se añade al catálogo `Ajuste` (nunca un secreto).
- Un parámetro configurable nuevo por local se añade a `ParametrosPorDefecto` y su tooltip a `parametros.properties`.

### Idioma

- El dominio, los mensajes y los códigos de error van en español (`usuario`, `reserva`, `NO_ENCONTRADO`).
- Los mensajes de error que ve el usuario final van en español.

---

## Tests

- Cada cambio va con sus tests; `mvn verify` tiene que pasar antes de mergear.
- Los módulos usan H2 en memoria. `app` usa la BBDD PostgreSQL `aljawas_test`, que se limpia en cada
  ejecución. `./dev-start.sh` la crea; a mano:
  `docker exec aljawas-db psql -U postgres -c "CREATE DATABASE aljawas_test"`.
- Los tests de endpoint usan RestAssured. El token se genera con `JwtService.generarJwt(...)` y los
  permisos que haga falta.
- `ContratoOpenApiTest` falla si un endpoint queda sin tipar o con un `operationId` repetido.
- `FormatoErrorTest` comprueba el formato común de error.

---

## Documentación

- `docs/TODOS.md` es un documento vivo: se actualiza **en la misma rama** que el cambio (qué se ha hecho,
  qué queda, número de tests y última migración).
- Los endpoints no se documentan a mano. El OpenAPI se genera del código; `docs/API.md` recoge solo
  las convenciones transversales.
- No se añaden a la raíz resúmenes de sesión ni informes de estado: para eso están el historial de git y
  `docs/TODOS.md`.
