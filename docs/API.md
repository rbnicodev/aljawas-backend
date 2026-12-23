# Contrato de la API

El contrato de la API es el documento OpenAPI que genera el backend:

- `GET /openapi.json`: documento OpenAPI 3.1, del que el frontend genera su cliente tipado.
- `GET /swagger-ui`: explorador interactivo.

Ejemplos de generación desde un backend arrancado en local:

```bash
# Solo tipos TypeScript
npx openapi-typescript http://localhost:8080/openapi.json -o src/api/esquema.d.ts
# Cliente completo
npx @openapitools/openapi-generator-cli generate -i http://localhost:8080/openapi.json -g typescript-fetch -o src/api
```

Cada endpoint tiene un `operationId` corto y estable (el nombre del método Java, prefijado con el módulo si
se repite) y una única etiqueta por módulo: Auth, Usuarios, Perfiles, Locales, Noticias, Adjuntos, Tesoreria,
Mesas, Reservas, Parametros.

## Formato de respuesta

Toda respuesta JSON usa el mismo envoltorio (`ApiResponse<T>` en `shared`):

```json
{ "success": true, "data": { ... }, "message": "Usuario obtenido exitosamente" }
```

```json
{ "success": false, "error": "NO_ENCONTRADO", "message": "Usuario no encontrado" }
```

- En el spec, cada tipo de `data` aparece como su propio esquema: `ApiResponseUsuarioResponseDto`,
  `ApiResponseListMenuResponseDto`, etc. Todos los errores usan el esquema `RespuestaError`.
- El frontend decide por `error` (código estable) y muestra `message` (texto en español).
- Los `DELETE` de baja lógica responden 200 con `data: null`. Logout, cambio, recuperación y
  restablecimiento de contraseña responden **204** sin cuerpo.
- Las altas responden **201**.

## Paginación

Los listados paginados aceptan `?page=` (desde 1, por defecto 1) y `?pageSize=` (por defecto 20, máximo 100).
Añaden:

```json
"pagination": { "total": 57, "page": 2, "pageSize": 20, "hasMore": true }
```

Si los valores no son válidos, la respuesta es 400 `PAGINACION_INVALIDA`.
Son paginados: usuarios, noticias, reservas de día y movimientos de tesorería.

## Autenticación

1. `POST /api/auth/login` (o el flujo OAuth) con un `dispositivo_id` estable por instalación.
   La respuesta trae `accessToken`, `refreshToken`, `expiresIn`, los datos del usuario y sus `permisos`.
2. Las llamadas protegidas llevan `Authorization: Bearer <accessToken>`.
3. Cuando el access token caduca (401 `NO_AUTENTICADO`), se llama a `POST /api/auth/refresh` con el refresh
   token. **El refresh token rota en cada llamada**, así que hay que guardar siempre el nuevo.
   - Si se reutiliza un refresh token ya rotado en los 30 s siguientes (peticiones concurrentes), se
     rechaza sin cerrar la sesión.
   - Pasado ese margen, se trata como un robo y se cierra la sesión de ese dispositivo.
4. `POST /api/auth/logout` cierra la sesión del dispositivo del token.

OAuth (Google, Facebook, Apple):

0. `GET /api/auth/oauth/proveedores` (público) lista los proveedores con credenciales configuradas, p. ej. `["google"]`.
   El frontend solo muestra esos botones.
1. `GET /api/auth/oauth/{proveedor}/login?dispositivo_id=` devuelve `login_url` y `state`.
2. El frontend redirige a `login_url`.
3. El proveedor vuelve con `code` y `state`, que se envían a `POST /api/auth/oauth/{proveedor}/callback`
   junto con el mismo `dispositivo_id`. El `state` es de un solo uso y caduca a los 10 minutos.

Las operaciones de login y contraseña tienen límite de peticiones. Al superarlo responden 429
`DEMASIADAS_PETICIONES` con la cabecera `Retry-After` en segundos.

En el spec, cada operación protegida declara el esquema `jwt` y en su descripción figuran los permisos que
exige. `GET /api/auth/me` devuelve los permisos actuales, para mostrar u ocultar opciones en la interfaz.

## Aislamiento por local

- Un usuario solo ve y modifica datos de su local. Pedir un recurso de otro local responde **404** (no 403),
  para no revelar que existe.
- El usuario god (`es_god` en `GET /api/auth/me`) administra la plataforma y **no accede a los datos de los socios**:
  usuarios, reservas, mesas, tesorería, existencias, tablón y adjuntos le responden 403 `SIN_PERMISOS`.
  Única excepción: el nombre y el email de quien administra cada local, para poder contactar (solo lectura).

## Administración de la plataforma (god)

| Pantalla | Endpoints |
|---|---|
| Estado | `GET /api/plataforma/resumen` (versión, BBDD y totales por local), `POST /api/plataforma/correo-prueba` |
| Locales | `GET/POST /api/locales`, `GET/PUT/DELETE /api/locales/{id}` (DELETE desactiva), `POST /api/locales/{id}/reactivar` |
| Administrador de un local | `administrador: {nombre, email}` al crear el local, o `GET/PUT /api/locales/{id}/administrador` |
| Ajustes de toda la plataforma | `GET /api/plataforma/ajustes`, `PUT/DELETE /api/plataforma/ajustes/{clave}` (DELETE: valor de fábrica) |
| Mensaje para todos | `GET /api/plataforma/aviso/programacion`, `PUT/DELETE /api/plataforma/aviso` |
| Parámetros comunes | `GET /api/plataforma/parametros`, `PUT/DELETE /api/plataforma/parametros/{clave}` |
| Parámetros de un local | `/api/parametros?localId=` (sin `localId`, 400 `LOCAL_REQUERIDO`) |
| Perfiles y roles de un local | `GET /api/perfiles?localId=`, `GET /api/roles?localId=` (solo lectura) |
| Registro de cambios | `GET /api/plataforma/auditoria` (paginado) |

- El formulario de ajustes se puede pintar solo con la respuesta: trae `seccion`, `descripcion`, `tipo`, `minimo`,
  `maximo`, `valor` y `valorDeFabrica`. Un ajuste nuevo en el backend aparece sin tocar el frontend.
- `GET /api/plataforma/aviso` es público: el mensaje general que toca ver ahora (vacío si no hay, si está programado para
  más tarde o si ya caducó). Se publica con `texto` y, opcionales, `desde` (sin ella, ya) y `horas` (sin ellas, no caduca).
  Hay un solo mensaje: publicar otro sustituye al anterior, también si estaba programado.
- El god nombra al administrador de un local solo mientras no haya ninguno con acceso; después, los nombra el local.
  `GET /api/locales/{id}/administrador` da su `estado` y los `administradores` (`nombre`, `email`, `conAcceso`), nada más.

## Cambios del contrato sin romper el frontend

Backend y frontend se despliegan por separado, así que el backend siempre debe funcionar con el frontend publicado:

1. Aquí solo se **añade**: endpoints, campos de respuesta y campos de petición opcionales. Quitar o renombrar algo se
   hace en dos pasos: primero deja de usarlo el frontend y después se quita aquí.
2. El `operationId` sale del nombre del método Java. Si uno nuevo repite el nombre de otro, **los renombra a los
   dos**: usar nombres únicos. `ContratoOpenApiTest` lo vigila con `app/src/test/resources/contrato-frontend.txt`.
3. Con el backend ya desplegado, en reserva-app se regenera `src/api/esquema.d.ts` (ver su CLAUDE.md) y se comprueba
   su build. El contrato está en `app/target/openapi/openapi.json` tras `mvn install -DskipTests`.

## Códigos de error

### Genéricos

| Código | HTTP | Cuándo |
|---|---|---|
| `PETICION_INVALIDA` | 400 | Petición mal formada o parámetros incoherentes |
| `JSON_INVALIDO` | 400 | El cuerpo no es JSON válido o no encaja con el tipo esperado |
| `DATOS_INVALIDOS` | 400 | Algún campo no cumple las validaciones |
| `CAMPO_REQUERIDO` / `BODY_REQUERIDO` | 400 | Falta un campo obligatorio o el cuerpo |
| `PAGINACION_INVALIDA` | 400 | `page` o `pageSize` fuera de rango |
| `NO_AUTENTICADO` | 401 | Falta el token, ha caducado o no es válido |
| `SIN_PERMISOS` | 403 | El token no tiene el permiso que exige el endpoint |
| `PERMISO_DENEGADO` | 403 | Comprobación de permiso dentro de la operación |
| `NO_ENCONTRADO` | 404 | El recurso no existe o es de otro local |
| `METODO_NO_PERMITIDO` | 405 | Verbo HTTP no soportado en esa ruta |
| `CONFLICTO` | 409 | Choca con el estado actual (p. ej. duplicado) |
| `TIPO_NO_SOPORTADO` | 415 | `Content-Type` distinto de JSON |
| `DEMASIADAS_PETICIONES` | 429 | Límite de peticiones superado; ver `Retry-After` |
| `ERROR_INTERNO` | 500 | Fallo no previsto (queda en el log) |

### Por módulo

| Módulo | Códigos |
|---|---|
| Auth | `CREDENCIALES_INCORRECTAS` (401), `LOCAL_DESACTIVADO` (403), `USUARIO_NO_DISPONIBLE` (401), `REFRESH_INVALIDO` (401), `OAUTH_FALLIDO` (401), `USUARIO_NO_REGISTRADO` (401), `EMAIL_NO_VERIFICADO` (401), `CUENTA_YA_VINCULADA` (409), `STATE_INVALIDO` (400), `ENLACE_INVALIDO` (400), `CONTRASENA_CORTA` (400), `CONTRASENA_INCORRECTA` (400) |
| Usuarios | `USUARIO_DUPLICADO` (409), `AUTO_DESACTIVACION` (400), `AUTO_ELIMINACION` (400), `ULTIMO_ADMINISTRADOR` (409), `PERFIL_REQUERIDO` (400), `PERFIL_INVALIDO` (400), `LOCAL_INVALIDO` (400), `LOCAL_NO_PERMITIDO` (403), `LOCAL_REQUERIDO` (400), `DNI_INVALIDO` (400), `DNI_DUPLICADO` (409), `NUMERO_SOCIO_INVALIDO` (400), `NUMERO_SOCIO_DUPLICADO` (409), `FECHA_INVALIDA` (400), `USUARIO_DE_BAJA` (409), `EMAIL_NO_ENVIADO` (503) |
| Perfiles | `PERFIL_DUPLICADO` (409), `PERFIL_EN_USO` (409), `PERFIL_DE_SISTEMA` (409), `AUTO_BLOQUEO` (409), `FUNCION_INVALIDA` (400), `FUNCIONES_REQUERIDAS` (400), `FUNCION_NO_DISPONIBLE` (409) |
| Locales (`/mio`) | `EMAIL_INVALIDO` (400), `FECHA_INVALIDA` (400), `LOCAL_REQUERIDO` (400) |
| Locales (god) | `ZONA_HORARIA_INVALIDA` (400), `LOCAL_CON_ADMINISTRADOR` (409), `SIN_PERFIL_ADMINISTRADOR` (409), `LOCAL_INVALIDO` (400), `USUARIO_DUPLICADO` (409), `EMAIL_NO_ENVIADO` (503) |
| Plataforma | `VALOR_INVALIDO` (400), `FECHA_INVALIDA` (400), `PARAMETRO_DE_CADA_LOCAL` (409), `EMAIL_NO_ENVIADO` (503) |
| Parámetros | `CLAVE_INVALIDA` (400), `TIPO_INVALIDO` (400), `VALOR_INVALIDO` (400), `PARAMETRO_SISTEMA` (409), `LOCAL_NO_PERMITIDO` (403) |
| Menús | `PRECIO_INVALIDO` (400) |
| Reservas de día | `FECHA_INVALIDA` (400), `DIA_OCUPADO` (409), `DIA_COMUN` (409), `RESERVA_PASADA` (409), `RESERVA_NO_PROPIA` (403) |
| Adjuntos | `ARCHIVO_VACIO` (400), `ARCHIVO_GRANDE` (413), `TIPO_NO_PERMITIDO` (415), `IMAGEN_INVALIDA` (400) |
| Tablón | `DEMASIADAS_IMAGENES` (400) |
| Tesorería | `CUENTA_DUPLICADA` (409), `CUENTA_CON_SALDO` (409), `CUENTA_CERRADA` (409), `CATEGORIA_COMUN` (409), `YA_ANULADO` (409), `NO_PENDIENTE` (409), `SIN_CUOTA` (409), `SIN_LOCAL` (403), `LOCAL_REQUERIDO` (400), `FORMATO_INVALIDO` (400), `RANGO_INVALIDO` (400) |
| Mesas | `FUERA_DE_PLAZO` (409), `TURNO_INICIADO` (409), `SIN_AFORO` (409), `RESERVA_EXISTENTE` (409), `NO_REDUCIR_COMENSALES` (409), `RESERVA_NO_PROPIA` (403), `SIN_LOCAL` (403), `LOCAL_AJENO` (403), `SIN_PLANTILLAS` (409), `PLATO_DUPLICADO` (409), `PLATO_EN_USO` (409), `PLATO_INVALIDO` (400), `PLATO_PRINCIPAL_OBLIGATORIO` (400), `PARAMETROS_VACIOS` (400), `PARAMETRO_DESCONOCIDO` (400), `PARAMETRO_INVALIDO` (400), `PARAMETRO_NO_CONFIGURADO` (409), `PARAMETRO_NO_EXISTE` (404), `PROGRAMA_NO_ENCONTRADO`, `TURNO_NO_ENCONTRADO`, `MENU_NO_ENCONTRADO`, `PLATO_NO_ENCONTRADO`, `PLANTILLA_NO_ENCONTRADA`, `RESERVA_NO_ENCONTRADA` (404) |
| Notificaciones | `SUSCRIPCION_INVALIDA` (400), `PUSH_NO_DISPONIBLE` (503), `PUSH_NO_ENVIADO` (503) |

## Reglas para endpoints nuevos (backend)

- Devolver `ApiResponse<T>` con el tipo concreto, nunca `Response`. SmallRye genera así el esquema de `data`.
- Señalar los errores lanzando `ApiException` (o la excepción del módulo, que extiende de ella) con un código
  en mayúsculas. No usar try/catch para traducirlos: `ApiExceptionMapper` ya lo hace.
- Las altas llevan `@ResponseStatus(201)`; las operaciones sin datos que devolver son `void` (204).
- Proteger con `@Secure(permissions = …)`. El filtro `ContratoApiFilter` lo publica en el spec.
- `ContratoOpenApiTest` falla si un endpoint queda sin tipar o con un `operationId` repetido.
- Si añades un código de error nuevo, añádelo a la tabla de arriba.
