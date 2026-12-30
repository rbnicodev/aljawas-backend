# Aljawas Backend - Estado y TODOs

Documento vivo: qué está implementado y qué queda pendiente, por prioridad. Se actualiza en la misma rama que cada cambio.

**Última revisión**: 2026-12-30 · 281 tests en verde (`mvn verify`) · última migración V52

---

## Pendiente (por prioridad)

### P1 - Seguridad de la autenticación
- [x] **Rate limiting** en `POST /api/auth/login`, `/recuperar-contrasena` (por IP y por email) y `/restablecer-contrasena` (por IP). Responde 429 con `Retry-After`. En memoria (`LimitadorPeticiones`): con varias instancias habría que pasarlo a un almacén compartido. `/refresh` no se limita: el refresh token no se puede adivinar (lo cubrirá la rotación).
- [x] **Bloqueo de cuenta temporal** (V26 `bloqueado_hasta`): tras `aljawas.auth.max-intentos-fallidos` (5) fallos, la cuenta se bloquea `aljawas.auth.minutos-bloqueo` (15) minutos. `bloqueado` queda solo para el bloqueo manual del administrador.
- [x] **Bloqueo/desbloqueo por un administrador**: `PUT /api/users/{id}` acepta `bloqueado` (true bloquea sin caducidad; false levanta también el temporal). La respuesta de usuario incluye `bloqueado` y `bloqueadoHasta`.
- [x] La IP del cliente se toma de la conexión; `X-Forwarded-For` solo se usa con `ALJAWAS_DETRAS_DE_PROXY=true`.
- [x] **Refresh tokens hasheados y rotados** (V27). En BBDD solo su SHA-256 (`TokensOpacos`). `POST /api/auth/refresh` devuelve un `refresh_token` nuevo y el anterior deja de valer. Presentar un token ya rotado: en los 30 s siguientes se rechaza sin más (refrescos simultáneos); después se asume robado y se cierra la sesión del dispositivo. **El cliente debe guardar el nuevo `refresh_token` de cada respuesta.**
- [x] **`state` de OAuth validado** (`EstadosOAuth`): `GET /api/auth/oauth/{proveedor}/login?dispositivo_id=...` (obligatorio) emite un state de un solo uso, válido 10 min y ligado al proveedor y al dispositivo. El callback debe traer ese `state` y el mismo `dispositivo_id`; si no, 400. En memoria, como el limitador.
- [x] Los clientes REST de OAuth no tenían URL base: el login OAuth fallaba siempre con 500. Configurados (`quarkus.rest-client.*-oauth.url`); Google usa dos clientes (token y userinfo OIDC están en hosts distintos).
- [x] **Vinculación de cuentas OAuth** (`CuentasOAuthService`). Antes el login OAuth no podía funcionar: solo reconocía cuentas ya vinculadas y nada las vinculaba. Además guardaba sin transacción, insertaba una fila por login (chocaba con la restricción única al segundo) y no comprobaba si el usuario estaba activo o bloqueado. Ahora la primera vez se vincula por email verificado con un usuario existente (nunca se crean usuarios) y después se reconoce por el id del proveedor. Códigos `USUARIO_NO_REGISTRADO`, `EMAIL_NO_VERIFICADO`, `CUENTA_YA_VINCULADA` y `USUARIO_NO_DISPONIBLE`. Apple: se envía `redirect_uri` al canjear el code y se comprueban emisor, audiencia y caducidad del `id_token`. Flujo completo cubierto por `LoginOAuthTest` con los proveedores simulados.
- [ ] Endpoint para desvincular una cuenta OAuth (hoy solo borrando la fila de `oauth_tokens`).
- [ ] **Probar el login OAuth con cuentas reales** de cada proveedor: nunca se ha podido ejecutar de extremo a extremo.
- [ ] **Apple**: con el scope `email` Apple exige `response_mode=form_post` (POST al `redirect_uri`), que una SPA no puede recibir. Hace falta un endpoint del backend que reciba ese POST y redirija al frontend. Además, el client secret de Apple es un JWT firmado con la clave de la cuenta que caduca (máx. 6 meses): generarlo en el backend en vez de configurarlo fijo.

### P2 - Contrato de la API para el nuevo frontend
El frontend actual (`reserva-app`) es un prototipo sin backend; se rehará sobre esta API. Antes conviene fijar el contrato:
- [x] **Formato de error único**: todo error responde `{ "success": false, "error": "CODIGO", "message": "..." }`. Las excepciones de dominio extienden `shared.error.ApiException` (un solo mapper); `ErroresGenericosMapper` cubre 404 de ruta, 405, 415, JSON mal formado (`JSON_INVALIDO`) y excepciones no previstas (500 `ERROR_INTERNO`, con log y sin filtrar detalles internos). `JwtFilter` (401 `NO_AUTENTICADO`, 403 `SIN_PERMISOS`) y auth usan el mismo formato. Códigos genéricos en `CodigosError`; los que estaban en inglés (`NOT_FOUND`, `CONFLICT`...) pasan a español.
- [x] **Un solo `ApiResponse`**, en `shared`.
- [x] **Respuestas de éxito de auth envueltas** en `ApiResponse` como el resto de la API: login, callbacks OAuth, refresh, `me` y URL de OAuth devuelven `{ success, data, message }` (los campos de `data` no cambian: `access_token`, `refresh_token`...).
- [x] Los recursos ya no traducen excepciones con `try/catch`: lanzan `ApiException` y la convierte el mapper.
- [x] **Paginación** con `?page=` (desde 1) y `?pageSize=` (20 por defecto, máx. 100; fuera de rango → 400 `PAGINACION_INVALIDA`). La respuesta añade `pagination: { total, page, pageSize, hasMore }`. En BBDD (`ConsultaPaginada`): noticias, reservas de días y movimientos de tesorería. En memoria (`Pagina.de`): usuarios. `GET /api/news` ya no carga las noticias de todos los locales para filtrarlas en Java.
- [ ] Paginación en mesas (reservas de un turno, mis reservas) si llegan a crecer.
- [x] **OpenAPI como contrato** (`/openapi.json`, guía en [`docs/API.md`](API.md)). Los endpoints devuelven `ApiResponse<T>` tipado en vez de `Response`, así el spec trae el esquema de cada `data`. `ContratoApiFilter` publica la seguridad de `@Secure` (esquema Bearer, 401/403, permisos), el 201 de `@ResponseStatus`, el esquema de error común `RespuestaError`, una etiqueta por módulo y operationIds cortos. `ContratoOpenApiTest` impide que un endpoint quede sin tipar.
- [x] Los fallos de Bean Validation (`@Valid`) responden 400 `DATOS_INVALIDOS` con el formato común (antes, el formato propio de Quarkus).
- [x] **Mesas usa `@Secure(permissions)`** como el resto de módulos. Antes comprobaba los permisos con una consulta propia a BBDD (`PermisosService`, eliminado) que no filtraba los roles inactivos. Ahora sale del token como en toda la API, y la falta de permiso responde 403 `SIN_PERMISOS` (antes `PERMISO_DENEGADO`). La regla de gestor dentro de las reservas usa `JwtPrincipal.tienePermiso`. Constantes `MESAS_*` en `Permisos`.
- [x] **Perfiles fijos por local** (decidido 2026-12-19): Usuario Estándar, Tesorero, Redactor de Noticias, Cuartelero (antes Chef / Gestor de Menús, V31) y Administrador Local (`PerfilesInicializador.PERFILES`). Se crean al dar de alta el local, con sus roles copiados de los globales; V28 los sembró en los locales que no tenían (antes solo LOCAL_DEMO: en un local nuevo no se podía dar de alta usuarios). `GET /api/perfiles` incluye los `permisos` de cada perfil. Si un local necesita perfiles propios, se añadiría su CRUD (el modelo ya es por local).

- [x] **Hora de España en el servidor** (`TZ` en el `Dockerfile`). El contenedor iba en UTC: los avisos salían 1 o 2 h
  tarde, los plazos de mesas se alargaban lo mismo y, de madrugada, «hoy» era aún el día anterior. Las fechas guardadas
  antes del cambio se quedan como estaban (1 o 2 h atrás), no se migran: no se distinguen de forma fiable.
- [ ] La zona horaria de cada local (`locales.zona_horaria`) se guarda, pero no se usa: todo va en hora peninsular.

### P2b - Funcionalidad nueva
- [ ] **Inventario de existencias** del local: bebida, comida, limpieza, enseres… Por definir: categorías, unidades,
  stock mínimo con aviso, quién lo gestiona (¿cuartelero?), si las reservas o el recordatorio de limpieza descuentan o
  piden reponer, y si las compras de tesorería suman existencias.

### P3 - Calidad e infraestructura
- [x] **CI** con GitHub Actions (`.github/workflows/ci.yml`): `mvn verify` con PostgreSQL 15 como servicio (`aljawas_test`) y claves JWT efímeras. Se ejecuta en push a `develop`/`master`, en PRs contra ellas y a mano.
- [x] Tests de endpoint de mesas (`MesasSeguridadTest`): permisos y rechazo entre locales (plantillas, turnos, menú, platos, reservas).
- [x] Quitados los `/health` manuales de cada módulo: se usa `quarkus-smallrye-health` (`/q/health`, `/q/health/live`, `/q/health/ready`).
- [x] Documentación ordenada. En la raíz quedan `README.md`, `AGENTS.md` (normas de trabajo, al día: `@Secure`, `ApiResponse<T>`, `ApiException`) y los scripts `dev-start/stop/reset.sh`; `dev-start.sh` crea también `aljawas_test`. En `docs/`: `API.md`, `ARQUITECTURA.md`, `OAUTH.md`, `TODOS.md` y `FRONTEND_ANALYSIS.md`. Se han borrado unos 30 documentos y scripts obsoletos o duplicados (siguen en el historial de git). `.env.example` reescrito con las variables reales (el anterior traía `drop-and-create` de Hibernate y una BBDD inexistente).

---

## Implementado

### Autenticación y permisos
- Login OAuth (Google, Facebook, Apple) y con email/contraseña (PBKDF2). JWT de acceso + refresh token por dispositivo; `refresh`, `logout`, `me` y cambio de contraseña.
- Alta de usuarios sin contraseña y recuperación de contraseña por email (ver módulo EMAIL más abajo).
- Autorización con `@Secure(permissions = {...})` / `@Secure(godOnly = true)`, comprobada por `JwtFilter`. Los permisos (`Permisos.java`, más `mesas.gestionar`) se asignan por perfil y viajan en el JWT; un usuario tiene un perfil.
- Aislamiento por local: un usuario solo accede a datos del `local_id` de su token; el god no accede a esos datos. El acceso a otro local responde 404.
- `GET /api/auth/test-token` solo existe en el perfil `dev` (`DevAuthResource`).

> El plan original de RBAC con `UserRole` y `@RequiresRole` quedó descartado en favor de `@Secure` y perfiles con permisos.

### Locales (solo god)
- `GET/POST /api/locales`, `GET/PUT/DELETE /api/locales/{id}`. Al crear un local se siembran sus parámetros desde `ParametrosPorDefecto`.

### Notificaciones push (módulo `notificaciones`, 2026-12-23, V50)
- [x] Web Push estándar, sin servicios de pago ni dependencias nuevas: `CifradoPush` (RFC 8291) y `ClavesPush` (VAPID).
  Complementan a los emails, no los sustituyen, y un fallo al enviar nunca afecta a la operación que las provoca.
- [x] Qué avisa (`TipoNotificacion`; cada dispositivo puede apagar los que quiera): reserva aprobada, rechazada o
  cancelada por otra persona (al socio); publicación nueva del tablón (a todos menos el autor); reserva por aprobar (a
  quien aprueba); gasto comunicado por un socio y pagos pendientes que tocan hoy, a la hora de los avisos (a tesorería).
  A quién se avisa se decide al enviar, con los permisos de la base de datos.
- [x] Ampliadas en la 1.17.0: gasto aprobado o rechazado, y deuda mensual (al socio, `PAGOS`); recordatorio de limpieza
  (`RESERVAS`, junto al email); mesas (`MESAS`): cambio de día u hora, mesa quitada por otra persona y últimas horas para
  apuntarse. Este último va una vez por turno (V51), unas 5 horas antes del cierre y nunca de noche
  (`ReglasMesa.momentoDeAvisar`), solo a quien no tiene mesa y si queda sitio y hay platos.
- [x] El servidor solo llama a los servicios de los navegadores conocidos (`aljawas.push.servicios`): la dirección la
  envía el cliente.
- [x] Las claves las crea el propio despliegue (`deploy/claves-push.sh`). Sin ellas (demo, desarrollo) la función no se ofrece.
- [ ] Probar en móviles reales. En iPhone solo funcionan con la app en la pantalla de inicio (iOS 16.4 o posterior).

### Administración de la plataforma (2026-12-23, V49)
- [x] El god ya no accede a los datos de los socios (usuarios, reservas, mesas, tesorería, existencias, tablón,
  adjuntos): solo a lo marcado con `godOnly` o `god = true` en `@Secure`. Antes pasaba en todo.
- [x] `/api/plataforma`: resumen, ajustes de toda la plataforma, parámetros comunes, aviso general, registro de cambios
  y prueba de correo. Lista de endpoints en [`API.md`](API.md).
- [x] Locales: alta con su administrador, invitación (`PUT /api/locales/{id}/administrador`) y reactivación. Desactivar
  un local ahora impide entrar a sus usuarios y para sus tareas automáticas (antes no tenía efecto).
- [x] El god ve el nombre y el email de quien administra cada local, para contactar (1.18.0). Nada más de ellos ni de otros
  socios (`PlataformaTest`), y quien administra lo lee en su Cuenta.
- [x] Un local no se puede quedar sin nadie con acceso que lo administre, por baja, bloqueo o cambio de perfil
  (`ULTIMO_ADMINISTRADOR`, 1.18.1).
- [x] Cuenta god con email real: `ALJAWAS_GOD_EMAIL` (ver DESPLIEGUE.md §13).
- [x] Frontend: pantallas del god y mensaje general (reserva-app 1.15.0).
- [x] El mensaje para todos se puede programar y caduca a las horas que se diga (`PUT /api/plataforma/aviso`). Hay uno solo.

### 0. Ajustes del local (2026-12-19)
- [x] `GET/PUT /api/locales/mio` (`admin.parametros`): el administrador edita los datos de su asociación: nombre,
  descripción, domicilio, contacto y, desde V37, `nif`, `numeroRegistro` y `fechaConstitucion`. No toca zona horaria,
  idioma ni moneda (eso sigue siendo del god en `PUT /api/locales/{id}`). Errores: `EMAIL_INVALIDO`, `FECHA_INVALIDA`.
- [x] Perfiles editables (`admin.perfiles`): `POST /api/perfiles`, `PUT /api/perfiles/{id}`, `DELETE /api/perfiles/{id}`
  con `{nombre, descripcion, funciones}`. Las funciones son los roles del local (`usuario`, `tesorero`, `noticias`,
  `cuartelero`, `administrador`); `usuario` se añade siempre y `administrador` va sola porque ya lo incluye todo.
  `PerfilDto` trae `funciones`, `usuarios` (socios activos) y `esSistema`. Los perfiles por defecto no se borran
  (`PERFIL_DE_SISTEMA`), ni los que tienen socios (`PERFIL_EN_USO`); nadie se quita la administración a su propio
  perfil (`AUTO_BLOQUEO`). Otros: `PERFIL_DUPLICADO`, `FUNCION_INVALIDA`, `FUNCIONES_REQUERIDAS`.
  Los cambios de permisos llegan a los socios al renovar el token.
- Normas del local: siguen en `/api/parametros/{clave}` (el frontend las presenta con textos propios).

### 1. Módulo USUARIOS (socios)
Libro de socios (V36, decidido 2026-12-19: todo socio tiene email y cuenta en la app). `nombre` es el nombre y
apellidos (ya no es único: se entra con el email; `nombre_completo` se unificó en él). Datos: `numeroSocio`
(correlativo por local si no se indica; único), `telefono`, `dni` (DNI o NIE con letra comprobada, único en el local),
`direccion`, `codigoPostal`, `localidad`, `provincia`, `fechaNacimiento`, `fechaAlta` (hoy por defecto) y `fechaBaja`
(se pone al dar de baja y se borra al readmitir). La respuesta trae además `perfilNombre`, `ultimoAcceso` y
`accesoPendiente` (no ha puesto contraseña ni vinculado Google/Apple). En los PUT, un texto vacío borra el dato.
- [x] `GET /api/users?bajas=true` - Socios dados de baja (solo quien gestiona usuarios); `GET /{id}` también los devuelve.
- [x] `POST /api/users/{id}/enlace-acceso` - Reenvía el email para poner contraseña (`users.crear` o `users.editar`; 409 `USUARIO_DE_BAJA`).
- [x] `GET/PUT /api/users/me` - Cada socio consulta y edita su nombre y datos personales (teléfono, DNI, nacimiento, dirección). Solo requiere sesión; email, nº de socio, perfil y fecha de alta no se tocan.

Endpoints para gestión de usuarios:
- [x] `GET /api/users` - Listar usuarios ✅ COMPLETADO
  - Response: `[{ id, name, email, photo?, localId }, ...]`
  - Parámetros: localId (opcional - solo admin/god ven todos)
  - Autenticación: `users.listar`
  
- [x] `GET /api/users/{id}` - Obtener detalles usuario ✅ COMPLETADO
  - Response: `{ id, name, email, photo?, localId, roles, perfil }`
  - Autenticación: `users.listar` + acceso al local
  
- [x] `POST /api/users` - Crear usuario ✅ COMPLETADO (`users.crear`)
- [x] `PUT /api/users/{id}` - Actualizar usuario ✅ COMPLETADO (`users.editar`)
- [x] `DELETE /api/users/{id}` - Desactivar usuario (baja lógica; no se puede desactivar a uno mismo) ✅ COMPLETADO (`users.eliminar`)

### 2. Módulo RESERVAS DE DÍAS
Cada socio reserva el local para un día entero. Como mucho una reserva activa por día y local
(índice único parcial `uk_reservas_day_local_fecha_activa`, V29).
- [x] `GET /api/reservations/day?desde=&hasta=`: calendario por rango, ordenado por fecha, con `usuarioNombre`
- [x] `GET /api/reservations/day/usuario/{id}`, `/local/{id}`, `/fecha/{fecha}`, `/{id}`
- [x] `POST /api/reservations/day`: sin `usuarioId`/`localId` reserva para uno mismo en su local. `DIA_OCUPADO` (409),
  `FECHA_INVALIDA` (400) para días pasados
- [x] `PUT /api/reservations/day/{id}`: solo cambia la descripción
- [x] `DELETE /api/reservations/day/{id}` (204): solo de hoy en adelante (`RESERVA_PASADA`, 409)
- [x] Reservar, editar o cancelar para otro socio exige `reservations.editar` (`RESERVA_NO_PROPIA`, 403)
- [x] Cancelar y volver a reservar el mismo día funciona (la restricción antigua contaba las canceladas)
- [x] Días comunes (`/api/reservations/dias-comunes`, V30): fiestas, reuniones… que nadie puede reservar (`DIA_COMUN`, 409).
  Los ve quien ve las reservas; los marca y quita quien tiene `reservations.editar`. No se marca un día ya reservado
  (`DIA_OCUPADO`): hay que cancelar antes esa reserva
- [x] Recordatorio de limpieza (V39): N días después del día reservado se envía a quien reservó un email para dejar el
  local limpio, recogido y con las existencias repuestas. Norma `reservas.dias_recordatorio_limpieza` (por defecto 1;
  0 = el mismo día; -1 = desactivado). A la hora del ajuste `aljawas.avisos.hora` (`aljawas.reservas.cron-recordatorio-limpieza`); uno
  por reserva (`recordatorio_enviado_en`), se reintenta 2 días si el correo falla y no se manda a canceladas
- [x] `POST /api/reservations/day/recordatorio-limpieza` (`reservations.editar`): envío a mano a quien tuvo el local
  en los últimos 7 días y aún no lo recibió, aunque la norma esté desactivada. Devuelve `{enviados, fallidos}`

### 3. Módulo TABLÓN (`/api/news`)
- [x] `GET /api/news` - Publicadas del local del token: primero las fijadas y luego de la más reciente (`news.listar`)
- [x] `GET /api/news/borradores` - Borradores del local (`news.crear` o `news.editar`)
- [x] `GET /api/news/{id}` - Un borrador solo lo ve quien puede redactar; para el resto, 404
- [x] `POST /api/news` - `{ titulo, contenido, subtitulo?, pie?, imagenUrl?, fijada?, publicar?, imagenes? }` (`news.crear`). El
  autor es siempre el usuario del token y el local, el suyo (el god indica `localId`). Sin `publicar` queda en borrador
- [x] `PUT /api/news/{id}` - Título, textos, `fijada` e `imagenes` (`news.editar`; `imagenes` null las deja como están)
- [x] `PUT /api/news/{id}/publish` publica (fecha de ahora) y `DELETE /api/news/{id}/publish` la retira a borradores
- [x] `DELETE /api/news/{id}` (`news.eliminar`)
- Respuesta con `autorNombre` y `fijada` (V33). Título y subtítulo hasta 255 caracteres (`DATOS_INVALIDOS`)
- [x] Fotos (V38, `noticia_imagenes`): `imagenes` son ids de adjuntos del ámbito TABLON del mismo local, en orden (la
  primera es la portada), sin repetir y hasta 10 (`DEMASIADAS_IMAGENES`); si alguna no vale, `IMAGEN_INVALIDA` (otro
  local, un justificante de tesorería o un PDF). Se suben antes con `POST /api/adjuntos` (`ambito=TABLON`).

### 4. Módulo MESAS M&C
Reservas de mesa para comer/cenar por turno (módulo `mesas`, migraciones V12, V13 y V14):
- [x] `GET/PUT /api/mesas/parametros` - Parámetros por local (aforo adultos/niños, plazos de edición y borrado)
- [x] `GET/POST /api/mesas/plantillas` - Plantillas de turno (jueves cena, viernes comida…)
- [x] `PUT/DELETE /api/mesas/plantillas/{id}` - Editar / desactivar plantilla (baja lógica)
- [x] `GET/POST /api/mesas/programas` - Programas (fiestas) que generan sus turnos desde las plantillas
- [x] `GET /api/mesas/programas/{id}/turnos` - Turnos de un programa
- [x] `PUT/DELETE /api/mesas/programas/{id}` - Renombrar o mover el programa (mueve todos los turnos; no si ya ha
  empezado: `PROGRAMA_EMPEZADO`) y borrarlo con sus turnos y menús (no con reservas: `PROGRAMA_CON_RESERVAS`)
- [x] `POST /api/mesas/programas/{id}/turnos`, `PUT/DELETE /api/mesas/turnos/{id}` - Turnos sueltos: añadir, cambiar
  nombre, día u hora (no si ha empezado) y borrar sin reservas (`TURNO_CON_RESERVAS`)
- [x] `POST /api/mesas/turnos/{id}/menu/copiar` - Copia precios y platos de otro turno sin duplicar nombres
- [x] `GET /api/mesas/turnos/{id}/menu` - Menú del turno (precios de adulto y niño + platos)
- [x] `PUT /api/mesas/turnos/{id}/menu/precios` - Precio del menú de adulto y de niño (por menú, no por plato)
- [x] `GET/POST /api/mesas/turnos/{id}/menu/platos` - Platos del menú (tipo entrante, principal o postre)
- [x] `PUT/DELETE /api/mesas/platos/{id}` - Editar / eliminar plato (409 `PLATO_EN_USO` si tiene reservas)
- [x] `GET /api/mesas/turnos/{id}/disponibilidad` - Aforo ocupado y libre del turno
- [x] `GET/POST /api/mesas/turnos/{id}/reservas` - Reservas del turno (gestión / crear)
- [x] `GET /api/mesas/reservas/mias` - Mis reservas del local
- [x] `PUT/DELETE /api/mesas/reservas/{id}` - Editar / cancelar reserva (dentro del plazo)
- [x] `PUT /api/mesas/turnos/{id}/limite-edicion` - Horas de edición del turno (NULL = global `mesas.horas_limite_edicion`) (V19)

Reglas: relación 1:1 menú–turno (`menus_mesa`) y los platos pertenecen a un menú (`platos_mesa`). Una reserva por usuario y turno, con N comensales adultos (plato principal obligatorio; entrante y postre opcionales) y niños sin platos. Precio = adultos × precio menú adulto + niños × precio menú niño (el niño es 0 € por defecto).

Aforo: adultos y niños tienen aforo propio por turno (`mesas.aforo_adultos_por_turno`, `mesas.aforo_ninos_por_turno`). Con aforo 40 caben 40 adultos y 40 niños.

Plazos (por turno, horas antes del inicio):
- LIBRE: antes de `mesas.horas_limite_borrado`. Se puede crear, editar y borrar.
- SOLO_AUMENTAR: entre el límite de borrado y el límite de edición. Solo se pueden añadir comensales, no quitarlos (`NO_REDUCIR_COMENSALES`). No se puede borrar (`FUERA_DE_PLAZO`).
- CERRADA: después del límite de edición. No se puede modificar.
- Los gestores (`mesas.gestionar`) no tienen plazos.
- Pasado el límite de edición tampoco se crean reservas nuevas (antes solo se bloqueaban al empezar el turno). El cierre
  manda aunque el límite de edición del turno sea mayor que el de borrado.
- El **cuartelero** (perfil Cuartelero, `mesas.gestionar`) edita menús y precios, ve todas las reservas con nombre y
  reserva en nombre de otro socio (`usuarioId` en `POST /turnos/{id}/reservas`), sin plazos.
- `GET /api/mesas/turnos/proximos`: turnos que no han empezado con programa, precios, nº de platos, aforo, la reserva
  del usuario (`miReservaId`), su `modo` (LIBRE, SOLO_AUMENTAR, CERRADA) y los límites de borrado y edición.

Cobro de menús: cada reserva con importe genera un **cargo** en la cuenta del socio (tesorería, categoría «Comidas y cenas», `origen = MENU_MESA`). Al cambiar el importe se anula y se crea otro; al borrar la reserva se anula. Una reserva ya pagada se puede modificar: el saldo del socio lo refleja. Al cambiar los precios del menú se recalculan las reservas ya hechas, y al mover o renombrar el turno, la fecha y el concepto de sus cargos; si tesorería anuló un cargo, no vuelve a cargarse.

### 4b. Módulo PARÁMETROS
Parámetros por local (tabla `parametros`, sembrados al crear el local desde `ParametrosPorDefecto`):
- [x] `GET /api/parametros` - Listar parámetros del local (`?localId=` obligatorio para god)  ✅ COMPLETADO
- [x] `GET /api/parametros/{clave}` - Obtener un parámetro ✅ COMPLETADO
- [x] `POST /api/parametros` - Crear parámetro ✅ COMPLETADO
- [x] `PUT /api/parametros/{clave}` - Actualizar valor y tooltip ✅ COMPLETADO
- [x] `DELETE /api/parametros/{clave}` - Eliminar parámetro ✅ COMPLETADO
- Autenticación: `admin.parametros`. El sembrado de valores por defecto corre al crear el local.
- Utilidad `ParametrosService` (`texto`, `entero`, `booleano`, `decimal`) para leer un parámetro por local en cada módulo.

### 5. Módulo MENÚS (eliminado)
El módulo genérico `/api/menus` era un resto de una versión anterior y se eliminó junto con su tabla (V32). Los menús
reales son los de cada turno de mesa (sección Mesas). Los permisos `menus.*` siguen protegiendo los platos de mesa.

### 6. Módulo TESORERÍA (`payments`, `/api/tesoreria`)
Contabilidad de la asociación (V34; sustituye a facturas y cobros). Decisiones (2026-12-19): cuota mensual igual para
todos los socios; el libro y las cuentas solo los ven tesorero y junta (`payments.listar`); varias cuentas de dinero;
justificantes con foto (adjuntos, sección 6b).

Modelo:
- **Cuentas de dinero** (`cuentas_tesoreria`): caja, bancos... con saldo inicial. Todo local nace con «Caja». Una
  cuenta con saldo no se puede cerrar (`CUENTA_CON_SALDO`).
- **Categorías** (`categorias_contables`) de ingreso o gasto: comunes (con `codigo`; `CUOTAS`, `APORTACIONES` y
  `COMIDAS` las usa el sistema) y propias de cada local.
- **Movimientos** (`movimientos`): libro único. Por tipo: `INGRESO`/`GASTO` (cuenta + categoría), `TRASPASO`
  (cuenta → cuenta), `CARGO` (lo que debe un socio: cuotas, aportaciones, menús), `COBRO` (el socio paga, entra en una
  cuenta), `GASTO_SOCIO` (gasto adelantado por un socio, pendiente de aprobación) y `PAGO_SOCIO` (se le devuelve
  dinero). La forma de cada tipo la garantiza un CHECK. **No se editan ni se borran: se anulan** (quién, cuándo, motivo).
- Criterio de devengo: el resultado (ingresos − gastos por categoría) cuenta cargos, ingresos, gastos y gastos de socio
  aprobados; los cobros y pagos a socios solo mueven dinero y la deuda del socio.
- **Saldo del socio** = cargos + pagos al socio − cobros − gastos aprobados (positivo = debe).
- **Cuotas**: parámetro `tesoreria.cuota_mensual` (0 = sin cuotas) y `usuarios.exento_cuota`. `CuotasProgramadas`
  genera cada día (03:15, `aljawas.tesoreria.cron-cuotas`) las del mes en curso que falten, a los socios activos no
  exentos dados de alta antes de fin de mes. Una cuota anulada no se regenera, salvo las
  que se anularon por poner la cuota a 0: si se rectifica, la próxima generación las vuelve a cargar.
  Desde el día `tesoreria.dia_carga_cuota` (28 por defecto; 0 = no se adelanta; en meses cortos, el último día) carga ya
  la del mes siguiente, con fecha del día 1, para quien la paga a final de mes. El aviso de deudas no la reclama hasta
  que empieza su mes, y un cambio de cuota corrige también las cargadas por adelantado. El día se cambia con
  `PUT /api/tesoreria/cuota/dia-carga` (`payments.procesar`), en Ajustes de tesorería.

Endpoints (`payments.listar` para leer, `payments.procesar` para apuntar; god con `?localId=`):
- [x] Socio: `GET /mi-cuenta` (saldo, cuota, exento, gastos pendientes), `GET /mi-cuenta/movimientos`,
  `POST /mi-cuenta/gastos` (comunica un gasto adelantado), `DELETE /mi-cuenta/gastos/{id}` (lo retira si sigue pendiente),
  `GET /categorias`, `GET /movimientos/{id}` (solo los suyos).
- [x] `GET /resumen?anio=` - Saldos de cuentas, lo que deben los socios y lo que se les debe, gastos pendientes y
  resultado del año por categoría.
- [x] `GET/POST /cuentas`, `PUT /cuentas/{id}`; `POST /categorias`, `PUT /categorias/{id}` (solo propias).
- [x] `GET /movimientos` (paginado; filtros `desde`, `hasta`, `tipo`, `estado`, `cuentaId`, `categoriaId`, `usuarioId`,
  `anulados`), `POST /movimientos`, `POST /movimientos/{id}/anular`.
- [x] `POST /cargos` - Pago puntual a varios socios o a todos (agrupados por `lote`).
- [x] `POST /movimientos/{id}/aprobar` (categoría y, opcionalmente, cuenta desde la que se le devuelve en el acto) y
  `/rechazar` (motivo).
- [x] `GET /socios`, `GET /socios/{id}` (saldos), `PUT /socios/{id}/exencion`, `PUT /cuota`, `POST /cuotas/generar`.
- Eliminados: `/api/payments/*`, `GET /api/users/{id}/balance` y `/balance-history`.

Pendiente:
- [x] Justificantes: `adjuntoId` en `POST /movimientos` y `/mi-cuenta/gastos` (el socio solo puede usar los que subió
  él) y `PUT /movimientos/{id}/adjunto` para añadirlo o cambiarlo después.
- [x] `GET /exportar?formato=xlsx|pdf&desde=&hasta=` (`payments.listar`; sin fechas, el año en curso) - Contabilidad
  del periodo para la gestoría (`InformeContableService`): datos de la asociación, resultado por categorías, dinero de
  cada cuenta (al empezar, entradas, salidas, al acabar), libro diario (solo confirmados y no anulados; columnas
  ingreso / gasto / otros) y saldos de socios al cierre. Excel con Apache POI (`ExportadorExcel`: hojas Resumen, Libro
  diario con autofiltro y Socios; totales como fórmulas ya calculadas) y PDF con OpenPDF (`ExportadorPdf`, A4).
  `FORMATO_INVALIDO` y `RANGO_INVALIDO` (inicio posterior al fin o más de ~10 años).

#### Abono a socio (V41)
- [x] Tipo `ABONO`: lo contrario del cargo. Rebaja lo que debe el socio y resta ingreso de su categoría (de ingreso;
  por defecto Aportaciones), sin mover dinero. Para el sobrante de una derrama, descuentos o cargos equivocados. Uno
  suelto con `POST /movimientos` (`tipo: ABONO`) o a varios/todos con `POST /api/tesoreria/abonos` (mismo cuerpo que
  `/cargos`). Lo que queda a favor del socio se le devuelve con `PAGO_SOCIO` o se descuenta de las próximas cuotas

#### Aviso de deudas (V40)
- [x] El día `tesoreria.dia_aviso_deudas` de cada mes (por defecto 5; 0 = no se envía; en meses cortos, el último
  día) se envía un email a cada socio activo con saldo pendiente, una vez por local y mes (`avisos_enviados`); si no
  sale ninguno se reintenta 2 días. A la hora del ajuste `aljawas.avisos.hora`, y 5 minutos (`aljawas.tesoreria.cron-aviso-deudas`)
- [x] `GET/PUT /api/tesoreria/aviso-deudas` (`payments.procesar`): día del aviso y último envío
- [x] `POST /api/tesoreria/aviso-deudas/enviar` (`payments.procesar`): envío a mano; cuenta como el del mes

### 6b. Módulo ADJUNTOS (`/api/adjuntos`, V35)
- [x] `POST /api/adjuntos` (multipart: `archivo`, `ambito` TESORERIA por defecto o TABLON) → `{ id, nombre, tipoMime, tamano }`.
  El tipo se deduce de los primeros bytes: JPEG, PNG, WebP, HEIC o PDF (si no, 415 `TIPO_NO_PERMITIDO`); máximo
  `aljawas.adjuntos.max-bytes` (10 MB, 413 `ARCHIVO_GRANDE`). TABLON exige `news.crear` o `news.editar`.
- [x] `GET /api/adjuntos/{id}` - Contenido, con caché privada inmutable. TESORERIA: quien lo subió o `payments.listar`;
  TABLON: todo el local. Si no, 404.
- Los archivos se guardan en `aljawas.adjuntos.directorio` (`ALJAWAS_ADJUNTOS_DIR`) como `local/año/mes/uuid.ext`.
  **En producción ese directorio debe estar en un volumen persistente y entrar en las copias de seguridad.**
- [x] Limpieza nocturna (`LimpiezaAdjuntos`, 03:45, `aljawas.adjuntos.cron-limpieza`): borra la fila y el archivo
  de los adjuntos que no usa ningún movimiento ni noticia y tienen más de `aljawas.adjuntos.margen-huerfanos` (P2D):
  fotos subidas y nunca guardadas, quitadas de una noticia o de noticias borradas.
- [x] Fotos en las noticias del tablón (ver módulo TABLÓN).

### 7. Módulo EMAIL y enlaces de contraseña
Módulo `mail` (`EmailService` sobre `quarkus-mailer`, SMTP configurable con `ALJAWAS_SMTP_*` / `QUARKUS_MAILER_*`) y enlaces de un solo uso (tabla `tokens_contrasena`, V25; solo se guarda el hash SHA-256 del token):
- [x] Alta de usuario sin contraseña: `POST /api/users` envía un enlace a `<ALJAWAS_FRONTEND_BASE_URL>/restablecer-contrasena` para que el usuario la establezca ✅ COMPLETADO
- [x] `POST /api/auth/recuperar-contrasena` - Envía el enlace de recuperación. Responde 204 exista o no el email ✅ COMPLETADO
- [x] `POST /api/auth/restablecer-contrasena` - `{ token, password_nueva }`. Token de un solo uso; revoca los refresh tokens del usuario ✅ COMPLETADO
- Validez del enlace: parámetro por local `usuarios.horas_validez_enlace_contrasena` (168 h por defecto).
- Si el envío del email falla, el alta se completa igualmente y el error queda en el log.

---

### 8. Despliegue (ver [DESPLIEGUE.md](DESPLIEGUE.md))
- [x] Imagen Docker JVM (`Dockerfile`, usuario 10001, healthcheck de `/q/health/ready`) y `deploy/`: Compose con
  Postgres, backend y Caddy (solo publica `/api/*`), scripts de primer arranque, actualización con vuelta atrás, copias
  de seguridad (con rclone fuera del servidor) y restauración. Probado de punta a punta en local.
- [x] CD: merge a `master` → imagen arm64 en GHCR → `deploy/actualizar.sh` por SSH. Frontend a Firebase Hosting.
- [x] Oracle Cloud, DuckDNS y secrets de GitHub dados de alta; en producción desde 2026-12-20.

### 9. Novedades 2026-12-20 / 21 (V42-V48)
- [x] **Gastos fijos** (V42) y **pagos pendientes** (V43) de tesorería.
- [x] **Existencias** (V44, módulo `inventario`, `/api/inventario`): catálogo con precio opcional, gastar/reponer por
  socio con cargo en tesorería (categoría «Consumo de existencias»), compras con gasto opcional, recuentos, mínimos e
  historial. Lo pendiente de reponer sale en el recordatorio de limpieza.
- [x] **Cuota mensual** (V45): cambio «desde» un mes (`tesoreria.cuota_desde` / `cuota_anterior`); sin endpoint para
  generar a mano (lo hace la tarea diaria); índice único de cuota vigente por socio y mes; cargo manual con categoría
  Cuotas = cuota de su mes.
- [x] **Aprobación de reservas de día** (V46, `reservations.aprobar`): pendientes, aprobar, rechazar con motivo y
  emails. V48 quita la restricción de V4 que impedía cancelar una reserva confirmada.
- [x] **Roles editables** (V47, `/api/roles`): la junta edita los permisos de los roles con capacidades y crea roles
  propios; los perfiles combinan cualquier rol del local.
- [x] Producción en Oracle Cloud con CD automático (ver DESPLIEGUE.md). Email por Gmail.
- [x] **Demo pública** (`app/.../demo`, ver DESPLIEGUE.md §12): `socio@demo` / `junta@demo` (contraseña `demo`) crean
  una peña de ejemplo para cada visitante, que se borra a la hora. Solo con `ALJAWAS_DEMO=true`, en una instalación
  aparte (otra BBDD, otras claves JWT, correo simulado).
- [x] **Auditoría del código** (V52). Aprobar un gasto dos veces a la vez ya no lo reembolsa dos veces; los gastos fijos
  de fin de mes se repasan los tres primeros días del siguiente; cambiar la contraseña cierra los demás dispositivos;
  el email no distingue mayúsculas al entrar ni al recuperar la contraseña; ya no se guardan el JWT de cada sesión ni
  los tokens de Google, Facebook y Apple. Los cargos automáticos (mesas y existencias) van por `CargosAutomaticosService`.
- [ ] Cambiar la cuota del mes en curso también cambia las cuotas apuntadas a mano a varios socios (`CuotasService.fijarCuota`
  filtra por `lote`, que también llevan esas): decidir si se respetan.
- [ ] Borrar en una migración futura las columnas que quedaron vacías en V52 (`sesiones_activas.ultimo_jwt_token` y
  los tokens de `oauth_tokens`).
- [ ] El rol Socio no tiene `reservations.cancelar`: decidir si los socios cancelan sus reservas (se activa desde
  Ajustes → Roles).

## Convenciones vigentes

- **Respuesta de éxito**: `{ "success": true, "data": ..., "message": "..." }`. Los métodos de recurso devuelven `ApiResponse<T>` con su tipo concreto (nunca `Response`); las altas llevan `@ResponseStatus(201)` y las operaciones sin datos son `void` (204). Ver `docs/API.md`.
- **Errores**: `{ "success": false, "error": "CODIGO", "message": "..." }`. El código es estable, en español y en mayúsculas (`NO_ENCONTRADO`, `FUERA_DE_PLAZO`, `PLATO_EN_USO`...); el frontend decide por `error`, no por `message`. Para un error de negocio, lanzar la excepción del módulo (extiende `ApiException`).
- **Listados paginados**: `?page=&pageSize=` y `pagination: { total, page, pageSize, hasMore }` junto a `data`. Ordenar siempre con un desempate único (id).
- 401 sin autenticar, 403 sin permiso, 404 si el recurso no existe **o es de otro local**.
- **Permisos**: un permiso nuevo se crea en una migración y se concede por nombre de rol (`WHERE r.nombre IN (...)`), así llega al rol global y a sus copias en cada local.
- Parámetros configurables por local en la tabla `parametros`; los nuevos se añaden a `ParametrosPorDefecto` y su tooltip a `parametros.properties`.
- Migraciones Flyway en `app/src/main/resources/db/migration`, numeración correlativa (la última es V52).
- Tests: los módulos usan H2 en memoria; `app` usa la BBDD PostgreSQL `aljawas_test` (ver README).
- Git Flow (ver `AGENTS.md`).
