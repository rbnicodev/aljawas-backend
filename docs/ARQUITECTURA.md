# Arquitectura

## Módulos

Proyecto Maven multimódulo. `app` es la única aplicación Quarkus desplegable y agrega al resto.

| Módulo | Contenido |
|---|---|
| `shared` | `ApiResponse<T>`, `ApiException` y mappers de error (`shared/error`), paginación (`shared/paginacion`), `TokensOpacos` |
| `auth` | JWT RS256 (`JwtService`), refresh tokens por dispositivo, login con contraseña (PBKDF2) y OAuth, `@Secure` + `JwtFilter`, limitador de peticiones, enlaces de contraseña |
| `mail` | `EmailService` sobre `quarkus-mailer` |
| `notificaciones` | Notificaciones push (Web Push) y los dispositivos que las reciben |
| `users` | Usuarios, perfiles y `PerfilesInicializador` |
| `locales` | Alta y gestión de locales (solo god). Al crear un local se siembran sus parámetros y perfiles |
| `parametros` | Parámetros configurables por local (`ParametrosService` para leerlos desde otros módulos) |
| `reservations` | Reservas de días |
| `mesas` | Reservas de mesa por turnos: plantillas, programas, turnos, menú del turno, aforo, plazos y cargo de menús en tesorería |
| `news` | Tablón de noticias |
| `adjuntos` | Archivos subidos (fotos de tickets, imágenes) guardados en disco |
| `payments` | Tesorería: cuentas de dinero, categorías, libro de movimientos, cuenta de cada socio y cuotas mensuales |
| `app` | Configuración, migraciones Flyway, `ContratoApiFilter` (OpenAPI), `ValidacionMapper` y tests de integración |

Los módulos no dependen entre sí salvo de `shared` y `auth` (y `users`/`mail`/`notificaciones` donde hace falta). La
integración entre módulos se hace por servicios CDI o por SQL sobre tablas compartidas.

## Usuarios, permisos y perfiles

```
permisos ──N:M── roles ──N:M── perfiles ──1:N── usuarios
            (roles_permisos)  (perfiles_roles)
```

- **Permiso:** un código como `users.crear` o `mesas.gestionar`. Las constantes están en `Permisos.java`.
- **Rol:** un grupo de permisos. Los roles de sistema globales (`local_id` NULL) son la plantilla, y cada
  local tiene su copia. Un rol inactivo no concede permisos.
- **Perfil:** lo que se asigna a un usuario (uno por usuario). Cada local tiene los mismos cinco perfiles:
  Usuario Estándar, Tesorero, Redactor de Noticias, Cuartelero y Administrador Local. Se definen
  en `PerfilesInicializador.PERFILES` y se crean al dar de alta el local.
- **God:** `usuarios.es_god`, sin local. Administra la plataforma (locales, ajustes, parámetros), pero no accede a los
  datos de los socios: `JwtFilter` solo le deja pasar a los endpoints con `@Secure(godOnly = true)` o `god = true`.
  Única excepción: nombre y email de quien administra cada local.
  Lo que cambia queda en la tabla `auditoria` (`AuditoriaGodFilter`). Su email se pone con `ALJAWAS_GOD_EMAIL`.

`PermisosUsuarioService.permisosDe` resuelve los permisos efectivos de un usuario. Viajan en el claim
`permissions` del JWT y se recalculan al hacer login y en cada `refresh`. Un cambio de perfil tarda, como
mucho, lo que dure el access token (60 min) en aplicarse.

`GET /api/auth/me` devuelve los permisos actuales; `GET /api/perfiles`, los perfiles del local con los
permisos de cada uno.

## Autenticación

- **Access token:** JWT RS256, válido 60 minutos. Claims: `sub`, `email`, `local_id`, `es_god`,
  `permissions`, `dispositivo_id`.
  - Las claves se leen de `ALJAWAS_JWT_PRIVATE_KEY_LOCATION` / `ALJAWAS_JWT_PUBLIC_KEY_LOCATION` (por defecto
    `~/.config/aljawas/jwt/`) y nunca están en el repositorio.
- **Refresh token:** opaco, uno por dispositivo, válido 7 días (ajuste `aljawas.sesion.dias-inactividad`). En la BBDD solo se guarda su SHA-256.
  - **Rota en cada uso.** Si se reutiliza un token ya rotado más de 30 s después, se cierra la sesión de ese
    dispositivo (detección de robo).
- **Login con contraseña:**
  - Límite de peticiones por IP y por email.
  - Bloqueo temporal de la cuenta tras 5 fallos seguidos.
  - El bloqueo manual lo pone un administrador.
- **Alta de usuarios sin contraseña:** se envía por email un enlace de un solo uso para establecerla. El mismo
  mecanismo sirve para recuperar la contraseña.
- **OAuth:** ver [OAUTH.md](OAUTH.md).

`JwtFilter` valida el token y aplica `@Secure`. Las respuestas 401 y 403 usan el formato común.

## Aislamiento por local

- Cada usuario pertenece a un local. Las consultas de los servicios filtran por el `local_id` del token.
- Un recurso de otro local responde 404, para no revelar que existe.
- El god solo toca la configuración de un local (parámetros), indicando `?localId=`; si no, 400 `LOCAL_REQUERIDO`.
- Un local desactivado conserva sus datos, pero nadie entra en él y no genera cuotas, gastos fijos ni avisos.

## Configuración

| Qué | Dónde | Quién lo cambia |
|---|---|---|
| Ajustes de toda la plataforma | Catálogo `Ajuste`; lo cambiado, en `ajustes_plataforma` (`Ajustes`) | El god, sin reiniciar |
| Valores iniciales de los parámetros de local | `ParametrosPorDefecto`; lo cambiado, en `ajustes_plataforma` | El god |
| Parámetros de un local | Tabla `parametros` | El administrador del local (y el god) |
| Infraestructura y secretos (BBDD, SMTP, claves, OAuth) | Variables de entorno | Quien tiene acceso al servidor |

## Formato de la API

Envoltorio `ApiResponse<T>`, códigos de error estables, paginación y contrato OpenAPI: ver [API.md](API.md).

## Base de datos

- PostgreSQL 15. El esquema lo gestiona solo Flyway (`quarkus.hibernate-orm.database.generation=none`).
- Migraciones en `app/src/main/resources/db/migration`, aplicadas al arrancar.
- Una migración aplicada no se edita nunca; los datos de referencia (permisos, roles, perfiles) también se
  siembran por migración.
- Desarrollo usa `aljawas_dev`. Los tests de `app` usan `aljawas_test`, que se limpia en cada ejecución.

## Configuración

`app/src/main/resources/application.properties` con valores por defecto para desarrollo. En otros entornos
se sobrescribe por variables de entorno (ver `.env.example`). Las credenciales reales (OAuth, SMTP, claves
JWT) no van nunca en el repositorio.
