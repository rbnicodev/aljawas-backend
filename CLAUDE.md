# CLAUDE.md

@AGENTS.md

Lo de arriba (AGENTS.md) son las normas del repositorio. Aquí va lo que un asistente necesita además para trabajar
en Aljawas sin preguntar lo que ya está decidido.

## Qué es

Backend (Java 25, Quarkus, PostgreSQL, Maven multimódulo) de la app de un local social: socios que reservan el
local por días, comidas y cenas (mesas), tablón, tesorería de la asociación, existencias, perfiles y roles. La usan
socios reales a diario, casi siempre desde el móvil. El frontend es otro repo: `rbnicodev/reserva-app`.

**Habla con el usuario en español.**

## Producción y despliegue

- Producción: VM de Oracle Cloud (Always Free), con Docker Compose (Postgres + backend + Caddy) y HTTPS en
  `aljawas-app-backend.duckdns.org`. Frontend en https://aljawas-app.web.app.
- **CD automático**: merge a `master` → CI → imagen arm64 → despliegue por SSH con vuelta atrás si falla. No hay que
  hacer nada más; no vigiles el CI/CD salvo que el siguiente paso dependa de él (p. ej. antes de publicar el frontend).
- **Orden**: una función que toca backend y frontend se publica primero en el backend y, **cuando está desplegado**,
  se publica el frontend. Si no, la app pública llama a endpoints que aún no existen.
- Hosting estrictamente gratis y siempre encendido. No propongas nada de pago.
- La dirección de la app antigua (`aljawas-a3504.web.app`) es ahora la **demo pública** (decisión del usuario,
  2026-12-21): la publica el CD de reserva-app desde master. La rama `main` de reserva-app no se toca.
- **Demo**: misma imagen, servicios `db-demo`/`backend-demo` aislados (DESPLIEGUE.md §12). Los datos de ejemplo están
  en `DemoService`: si una función nueva cambia algo que la demo enseña, actualízalos para que la demo la muestre.
- Sin acceso a producción desde un entorno en la nube: si hace falta mirar la BBDD real o los logs, se le dice al
  usuario qué comprobar. No se piden ni se escriben secretos (claves, contraseñas, tokens) en el chat ni en el repo.

## Versiones (release)

`release/X.Y.Z` desde develop → se cambia la versión `X.Y.Z-SNAPSHOT` → `X.Y.Z` en **todos** los `pom.xml` y en
`quarkus.smallrye-openapi.info-version` (application.properties) → merge `--no-ff` a master + tag `vX.Y.Z` → merge a
develop → en develop, siguiente `-SNAPSHOT`. Las funciones nuevas suben el minor; los arreglos, el patch.
Tras cambiar versiones, `mvn -o install -DskipTests` para que los módulos se resuelvan entre sí.

## Tests

- `mvn -B -ntp verify` tiene que pasar entero antes de mergear (más de 230 tests). Un test concreto:
  `mvn -B -pl app test -Dtest=NombreTest` (antes `mvn install -DskipTests` si tocaste otros módulos).
- En una máquina limpia (Claude Code en la nube), `scripts/entorno-claude.sh` instala JDK 25, Maven, PostgreSQL con
  `aljawas_test` y claves JWT de prueba, como el CI.
- **No des por buena una compilación o un paso sin ver su resultado.** Un comando encadenado que falla en silencio
  ya publicó una versión rota.

## Contrato con el frontend

El frontend genera sus tipos del OpenAPI. Al compilar (`mvn install -DskipTests`) el contrato queda en
`app/target/openapi/openapi.json`, sin arrancar nada. Un endpoint nuevo o cambiado implica regenerar
`src/api/esquema.d.ts` en reserva-app (ver su CLAUDE.md) **y comprobar que su build pasa**.
El contrato solo crece: no se quita ni renombra nada que use el frontend publicado (reglas en `docs/API.md`).

## Decisiones de negocio ya tomadas

- **Reservas de día**: una por día y local. El nombre de quien reserva es **público a propósito** (local entre
  amigos: se sabe quién lo tuvo). Una reserva nueva queda pendiente (`confirmada = false`) y ya ocupa el día; quien
  tiene `reservations.aprobar` recibe email y la aprueba o la rechaza con motivo (libera el día, email al socio).
  Quien puede aprobar reserva ya aprobado. Recordatorio de limpieza X días después.
- **Tesorería**: contabilidad completa de la asociación. Cuota mensual igual para todos; cambia «desde» un mes; una
  sola cuota vigente por socio y mes (índice único); un cargo manual con categoría Cuotas cuenta como la cuota de su
  mes. Los libros solo los ven tesorero y junta. Varias cuentas (caja, banco...). Justificantes con foto.
- **Existencias**: gastar algo con precio genera un cargo al socio; reponer el mismo producto lo anula (FIFO); lo
  repuesto de más solo suma existencias (no da dinero ni crédito); no se repone otro producto en su lugar.
- **Roles y perfiles**: un perfil combina roles; la junta edita los roles marcando capacidades
  (`RolesService.CATALOGO`). Un permiso nuevo que deba poder darse desde la app tiene que entrar en alguna capacidad.
  Nadie puede quitarse a sí mismo la gestión de perfiles y roles (`AUTO_BLOQUEO`).
- **God (administrador de la plataforma)**: crea y gestiona locales, ajustes y parámetros comunes, y **no ve datos de
  socios, pagos, reservas ni adjuntos** (decisión del usuario, 2026-12-23). Única
  excepción, también suya: el nombre y el email de quien administra cada local, en solo lectura, para contactar; quien
  administra lo lee en su Cuenta. Nombra al administrador de un local solo
  mientras no haya ninguno con acceso, y no edita sus roles, para que no pueda colarse. Ver `docs/API.md`.
- Email por Gmail (cuenta personal del usuario con alias aljawas.app@gmail.com).

## Commits

Conventional Commits en español, como dice AGENTS.md. Los commits de un asistente terminan con su `Co-Authored-By`.
