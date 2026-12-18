# OAuth2 MVP - TODOs y Próximas Fases

## Fase Actual: MVP OAuth2 ✅ COMPLETADO

### ✅ Completados
- [x] Implementar Google OAuth
- [x] Implementar Facebook OAuth
- [x] Implementar Apple OAuth
- [x] Crear JWT Service para generar y validar tokens
- [x] Crear JWT Filter para validar endpoints protegidos
- [x] Crear modelos de base de datos (OAuthToken, RefreshToken, SesionActiva)
- [x] Crear 67 unit tests (100% passing)
- [x] Compilación exitosa del proyecto completo
- [x] Merge a develop branch
- [x] Crear tag v0.1.0-oauth-mvp

---

## Fase 1.5: APIs Requeridas por el Frontend - INMEDIATA

**Estado**: Análisis completado - Frontend requiere estas APIs para funcionar
**URL Frontend**: https://aljawas-a3504.web.app

### TODOs Críticos (Alto Impacto - Bloquean el Frontend)

#### 1. Módulo USUARIOS
Endpoints para gestión de usuarios:
- [x] `GET /api/users` - Listar usuarios ✅ COMPLETADO
  - Response: `[{ id, name, email, photo?, localId }, ...]`
  - Parámetros: localId (opcional - solo admin/god ven todos)
  - Autenticación: @RequiresRole({USUARIO, ...}) (cualquiera)
  
- [x] `GET /api/users/{id}` - Obtener detalles usuario ✅ COMPLETADO
  - Response: `{ id, name, email, photo?, localId, roles, perfil }`
  - Autenticación: @RequiresRole({USUARIO}) + validar acceso local
  
- [x] `GET /api/users/{id}/balance` - Deuda total del usuario ✅ COMPLETADO
  - Deuda = suma de (importe − cobrado) de sus facturas. Excluye facturas comunes (sin usuario).
  - Autenticación: `payments.listar`
- [x] `POST /api/users` - Crear usuario ✅ COMPLETADO (`users.crear`)
- [x] `PUT /api/users/{id}` - Actualizar usuario ✅ COMPLETADO (`users.editar`)
- [x] `DELETE /api/users/{id}` - Desactivar usuario (baja lógica; no se puede desactivar a uno mismo) ✅ COMPLETADO (`users.eliminar`)

#### 2. Módulo RESERVAS DE DÍAS
Endpoints para reservar disponibilidad de días:
- [x] `GET /api/reservations/day` - Listar reservas ✅ COMPLETADO
  - Response: `[{ id, date, time, userId, userName, localId, status }, ...]`
  - Parámetros: date, localId, userId (filtros)
  - Autenticación: @RequiresRole({USUARIO, ...})
  
- [x] `POST /api/reservations/day` - Crear reserva ✅ COMPLETADO
  - Request: `{ date, time, userId, description? }`
  - Response: `{ id, date, time, userId, status: "pending" }`
  - Autenticación: @RequiresRole({USUARIO, ADMINISTRADOR, GOD})
  
- [x] `PUT /api/reservations/day/{id}` - Actualizar reserva ✅ COMPLETADO
  - Request: `{ date?, time?, status? }`
  - Autenticación: @RequiresRole({ADMINISTRADOR, GOD})
  
- [x] `DELETE /api/reservations/day/{id}` - Cancelar reserva ✅ COMPLETADO
  - Autenticación: @RequiresRole({USUARIO, ADMINISTRADOR, GOD}) + validar propiedad

#### 3. Módulo TABLÓN (News/Bulletin Board)
Endpoints para noticias y anuncios:
- [x] `GET /api/news` - Listar noticias ✅ COMPLETADO
  - Response: `[{ id, title, content, createdAt, updatedAt, author }, ...]`
  - Parámetros: localId (auto-filtrar por local del usuario)
  - Autenticación: @RequiresRole({USUARIO, ...})
  
- [x] `POST /api/news` - Crear noticia (solo admin) ✅ COMPLETADO
  - Request: `{ titulo, subtitulo?, contenido, pie?, ... }`
  - Response: `{ id, titulo, subtitulo, contenido, pie, autorId, publicada, fechaCreacion, fechaActualizacion }`
  - Autenticación: @RequiresRole({NOTICIAS, ADMINISTRADOR, GOD})
  
- [x] `PUT /api/news/{id}` - Actualizar noticia ✅ COMPLETADO
  - Request: `{ titulo?, subtitulo?, contenido?, pie?, publicada? }`
  - Autenticación: @RequiresRole({NOTICIAS, ADMINISTRADOR, GOD})
  
- [x] `DELETE /api/news/{id}` - Eliminar noticia ✅ COMPLETADO
  - Autenticación: @RequiresRole({NOTICIAS, ADMINISTRADOR, GOD})

#### 4. Módulo MESAS M&C
Reservas de mesa para comer/cenar por turno (módulo `mesas`, migraciones V12, V13 y V14):
- [x] `GET/PUT /api/mesas/parametros` - Parámetros por local (aforo adultos/niños, plazos de edición y borrado)
- [x] `GET/POST /api/mesas/plantillas` - Plantillas de turno (jueves cena, viernes comida…)
- [x] `PUT/DELETE /api/mesas/plantillas/{id}` - Editar / desactivar plantilla (baja lógica)
- [x] `GET/POST /api/mesas/programas` - Programas (fiestas) que generan sus turnos desde las plantillas
- [x] `GET /api/mesas/programas/{id}/turnos` - Turnos de un programa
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

Facturación: cada reserva actualiza una factura de menús por usuario y local (`facturas`, `usuario_id` informado). Si ya hay cobros que superan el nuevo importe, la reserva se rechaza (`IMPORTE_INFERIOR_COBRADO`). Por eso una reserva con cobros parciales no se puede borrar.

#### 4b. Módulo PARÁMETROS
Parámetros por local (tabla `parametros`, sembrados al crear el local desde `ParametrosPorDefecto`):
- [x] `GET /api/parametros` - Listar parámetros del local (`?localId=` obligatorio para god)  ✅ COMPLETADO
- [x] `GET /api/parametros/{clave}` - Obtener un parámetro ✅ COMPLETADO
- [x] `POST /api/parametros` - Crear parámetro ✅ COMPLETADO
- [x] `PUT /api/parametros/{clave}` - Actualizar valor y tooltip ✅ COMPLETADO
- Autenticación: `admin.parametros`. Sin DELETE: el sembrado solo corre al crear el local.
- Utilidad `ParametrosService` (`texto`, `entero`, `booleano`, `decimal`) para leer un parámetro por local en cada módulo.

#### 5. Módulo MENÚS
Endpoints para gestión de menús:
- [x] `GET /api/menus` - Listar menús ✅ COMPLETADO
  - Response: `[{ id, name, description, items: [...], available, localId }, ...]`
  - Parámetros: localId, available (bool)
  - Autenticación: @RequiresRole({USUARIO, ...})
  
- [x] `GET /api/menus/{id}` - Obtener detalles menú ✅ COMPLETADO
  - Response: `{ id, name, description, items: [{ id, name, price, description }], ... }`
  - Autenticación: @RequiresRole({USUARIO, ...})
  
- [x] `POST /api/menus` - Crear menú (admin) ✅ COMPLETADO
  - Request: `{ name, description, items: [...], available? }`
  - Autenticación: @RequiresRole({MENUS, ADMINISTRADOR, GOD})
  
- [x] `PUT /api/menus/{id}` - Actualizar menú ✅ COMPLETADO
  - Autenticación: @RequiresRole({MENUS, ADMINISTRADOR, GOD})
  
- [x] `DELETE /api/menus/{id}` - Eliminar menú ✅ COMPLETADO
  - Autenticación: @RequiresRole({MENUS, ADMINISTRADOR, GOD})

#### 6. Módulo PAGOS (facturas y cobros)
Dos conceptos separados (migración V18):
- **Factura** (`facturas`): obligación de pago. `usuario_id` NULL = común del local (p. ej. mensualidades). Con `usuario_id` = por usuario (p. ej. menús de mesa, `concepto = menus_mesa`).
- **Cobro** (`pagos`): hecho de pagar. Puede referenciar una factura (`factura_id`) o ser libre.
- El estado (pendiente / pagado) se calcula: `pendiente = importe − SUM(cobros)`. No se almacena.
- Un cobro no puede superar lo pendiente de la factura (bloqueo pesimista). Un cobro sobre una factura de otro usuario se rechaza.

Endpoints:
- [x] `GET /api/payments` - Listar cobros del local ✅ COMPLETADO
  - Autenticación: `payments.listar`
- [x] `POST /api/payments` - Registrar cobro (opcionalmente contra una factura) ✅ COMPLETADO
  - Autenticación: `payments.procesar`
- [x] `GET /api/payments/{id}` y `GET /api/payments/usuario/{id}` - Cobros por id o por usuario ✅ COMPLETADO
  - Autenticación: `payments.listar`
- [x] `GET /api/payments/facturas/local/{localId}` - Facturas del local (con cobrado y pendiente) ✅ COMPLETADO
  - Autenticación: `payments.listar`
- [x] `POST /api/payments/facturas` - Crear factura común o por usuario ✅ COMPLETADO
  - Autenticación: `payments.procesar`
- [x] `GET /api/payments/facturas/usuario/{usuarioId}` - Facturas de un usuario y las comunes del local. Lo puede ver el propio usuario, un god o quien tenga `payments.listar` (comprobado en código)
- [x] `GET /api/payments/facturas/{id}` - Factura por id ✅ COMPLETADO
  - Autenticación: `payments.listar`
- Eliminado: `GET /api/payments/usuario/{id}/saldo`. El saldo se obtiene de las facturas.
  
- [x] `GET /api/users/{id}/balance-history` - Facturas pagadas del usuario (sin CRUD propio) ✅ COMPLETADO
  - Facturas con cobrado ≥ importe.
  - Autenticación: `payments.listar`

#### 7. Módulo EMAIL y enlaces de contraseña
Módulo `mail` (`EmailService` sobre `quarkus-mailer`, SMTP configurable con `ALJAWAS_SMTP_*` / `QUARKUS_MAILER_*`) y enlaces de un solo uso (tabla `tokens_contrasena`, V25; solo se guarda el hash SHA-256 del token):
- [x] Alta de usuario sin contraseña: `POST /api/users` envía un enlace a `<ALJAWAS_FRONTEND_BASE_URL>/restablecer-contrasena` para que el usuario la establezca ✅ COMPLETADO
- [x] `POST /api/auth/recuperar-contrasena` - Envía el enlace de recuperación. Responde 204 exista o no el email ✅ COMPLETADO
- [x] `POST /api/auth/restablecer-contrasena` - `{ token, password_nueva }`. Token de un solo uso; revoca los refresh tokens del usuario ✅ COMPLETADO
- Validez del enlace: parámetro por local `usuarios.horas_validez_enlace_contrasena` (168 h por defecto).
- Si el envío del email falla, el alta se completa igualmente y el error queda en el log.

### Estructura de Respuesta Estándar

Todas las APIs deben seguir este patrón:

**Success Response** (200, 201):
```json
{
  "success": true,
  "data": { /* contenido */ },
  "message": "Operación exitosa"
}
```

**List Response** (200):
```json
{
  "success": true,
  "data": [
    { /* items */ }
  ],
  "pagination": {
    "total": 100,
    "page": 1,
    "pageSize": 20,
    "hasMore": true
  }
}
```

**Error Response** (400, 401, 403, 500):
```json
{
  "success": false,
  "error": "ErrorCode",
  "message": "Descripción del error",
  "details": { /* info adicional */ }
}
```

### Validaciones Críticas

✅ **Todas las APIs DEBEN validar**:
1. Autenticación JWT (Bearer token)
2. Roles del usuario (@RequiresRole)
3. Acceso local (usuario no-god solo ve datos de su local)
4. Parámetros requeridos
5. Formato de datos

✅ **Respuestas de Error Estándar**:
- 401: "No autenticado. Por favor inicia sesión"
- 403: "No tienes permisos para acceder a este recurso"
- 400: "Parámetros inválidos. Verifica [campo]"
- 404: "Recurso no encontrado"
- 500: "Error del servidor. Por favor intenta más tarde"

---

## Fase 2: Control de Acceso Basado en Roles (RBAC) - PRÓXIMA

**Estado**: Especificación completa lista
**Dependencias**: Fase 1.5 en progreso

### TODOs Críticos (Alto Impacto)

#### 1. Crear Enum de Roles
- [ ] Crear `auth/src/main/java/com/aljawas/backend/auth/enums/UserRole.java`
- [ ] Definir roles según especificación:
  ```java
  public enum UserRole {
      USUARIO("usuario", "Usuario estándar"),           // Mínimos permisos
      TESORERO("tesorero", "Acceso a pagos"),          // Usuario + Pagos
      NOTICIAS("noticias", "Acceso a noticias"),       // Usuario + Noticias
      MENUS("menus", "Acceso a menús"),                // Usuario + Menús
      ADMINISTRADOR("administrador", "Admin del local"), // Admin local
      GOD("god", "Super administrador");                // Admin global
      
      private final String codigo;
      private final String descripcion;
      
      // getters, toString, etc.
  }
  ```

#### 2. Crear Anotación @RequiresRole
- [ ] Crear `auth/src/main/java/com/aljawas/backend/auth/annotation/RequiresRole.java`
- [ ] Especificación de la anotación:
  ```java
  @NameBinding
  @Retention(RetentionPolicy.RUNTIME)
  @Target({ElementType.TYPE, ElementType.METHOD})
  public @interface RequiresRole {
      /**
       * Array de roles requeridos (OR logic - solo uno es necesario)
       */
      UserRole[] value() default {};
      
      /**
       * Si es true, solo usuarios god pueden acceder (ignora roles)
       */
      boolean godOnly() default false;
  }
  ```

#### 3. Crear RoleValidationFilter
- [ ] Crear `auth/src/main/java/com/aljawas/backend/auth/filter/RoleValidationFilter.java`
- [ ] Implementar validación de roles:
  - [ ] Extraer roles del JWT
  - [ ] Verificar si el endpoint tiene @RequiresRole
  - [ ] Validar que el usuario tenga al menos uno de los roles
  - [ ] Retornar 403 Forbidden si no tiene permisos
  - [ ] Permitir acceso si no tiene @RequiresRole definida
- [ ] Error response:
  ```json
  {
    "status": 403,
    "message": "No tienes permisos para acceder a este recurso",
    "requiredRoles": ["ADMINISTRADOR", "TESORERO"],
    "userRoles": ["USUARIO"]
  }
  ```

#### 4. Crear Tests para RBAC
- [ ] Crear `auth/src/test/java/com/aljawas/backend/auth/filter/RoleValidationFilterTest.java`
  - [ ] Test: usuario sin roles no puede acceder a endpoint protegido
  - [ ] Test: usuario con rol correcto puede acceder
  - [ ] Test: usuario god siempre puede acceder
  - [ ] Test: endpoint sin @RequiresRole permite cualquier usuario autenticado
  - [ ] Test: error response tiene estructura correcta
  - [ ] Test: validación case-insensitive de roles
- [ ] Mínimo 8 tests nuevos

#### 5. Actualizar JwtService
- [ ] Modificar `generarJwt()` para incluir roles en el JWT
  ```java
  public String generarJwt(Integer usuarioId, String email, Integer localId,
                          Boolean esGod, Set<UserRole> roles, String dispositivoId)
  ```
- [ ] Mapear UserRole enum a strings en JWT

#### 6. Actualizar JwtPayload
- [ ] Cambiar `Set<String> roles` a `Set<UserRole> roles` o mantener y validar
- [ ] Agregar método helper: `hasRole(UserRole role)`
- [ ] Agregar método helper: `hasAnyRole(UserRole... roles)`

#### 7. Integración con OAuthService
- [ ] En `procesarCallbackGoogle()`: asignar rol USUARIO por defecto
- [ ] En `procesarCallbackFacebook()`: asignar rol USUARIO por defecto
- [ ] En `procesarCallbackApple()`: asignar rol USUARIO por defecto
- [ ] Crear método: `crearOActualizarUsuario()` debe retornar roles del usuario

---

### TODOs Importantes (Media Prioridad)

#### 8. Sistema de Perfiles
- [ ] Crear modelo `Perfil` (1:N relación con Rol)
- [ ] Crear Flyway migration `V3__add_profiles_and_roles.sql`
  - [ ] `perfiles` table (id, nombre, descripcion, local_id)
  - [ ] `perfil_roles` table (perfil_id, rol_id)
  - [ ] `usuario_perfil` table (usuario_id, perfil_id) - 1:1 mapping
- [ ] Crear REST endpoint para administrar perfiles
  - [ ] GET `/api/admin/perfiles` - Listar perfiles
  - [ ] POST `/api/admin/perfiles` - Crear perfil
  - [ ] PUT `/api/admin/perfiles/{id}` - Actualizar perfil
  - [ ] DELETE `/api/admin/perfiles/{id}` - Eliminar perfil
  - [ ] POST `/api/admin/perfiles/{id}/roles` - Asignar roles

#### 9. Endpoint de Asignación de Roles
- [ ] Crear endpoint: `PUT /api/admin/usuarios/{id}/perfil`
- [ ] Validar que solo administrador puede asignar roles
- [ ] @RequiresRole({ADMINISTRADOR, GOD})
- [ ] Request body: `{ "perfilId": 1 }`

#### 10. Verificación de Localidad
- [ ] Crear validación para que usuarios no-god solo accedan a datos de su local
- [ ] Interceptor que valide `local_id` en JWT con recurso solicitado
- [ ] Error: "No tienes acceso a datos de otros locales"
- [ ] Aplicar a todos los endpoints que retornen datos específicos del local

---

### TODOs Técnicos (Mejoras de Calidad)

#### 11. Mejorar Validación de Roles en RoleValidationFilter
- [ ] Implementar @Priority(Priorities.AUTHORIZATION)
- [ ] Ejecutar después de JwtFilter (validar que usuario está autenticado)
- [ ] Logging detallado de intentos de acceso no autorizado
- [ ] Métricas/auditoría de intentos fallidos

#### 12. Crear EndpointSecurityHelper
- [ ] Crear utilidad para validar acceso en endpoints programáticamente
  ```java
  public class EndpointSecurityHelper {
      public static boolean userHasRole(JwtPayload payload, UserRole... roles)
      public static void requireRole(JwtPayload payload, UserRole... roles) 
          throws ForbiddenException
      public static void requireLocalAccess(JwtPayload payload, Integer localId)
          throws ForbiddenException
  }
  ```

#### 13. Mejorar Manejo de Errores
- [ ] Crear exception personalizada: `ForbiddenAccessException`
- [ ] Crear exception personalizada: `InsufficientRolesException`
- [ ] Crear ExceptionMapper para mapear excepciones a responses HTTP

#### 14. Tests Adicionales
- [ ] Test de integración: flujo completo autenticación + autorización
- [ ] Test: usuario con múltiples roles
- [ ] Test: usuario god ignorando validación de roles
- [ ] Test: auditoria de intentos fallidos

#### 15. Documentación
- [ ] Actualizar OAUTH_IMPLEMENTATION.md con ejemplos de @RequiresRole
- [ ] Crear RBAC_GUIDE.md con guía de uso
- [ ] Documentar cómo agregar roles a usuarios
- [ ] Documentar cómo verificar permisos en código

---

## Fase 3: Integración Completa con Usuarios y Locales

### TODOs Importantes
- [ ] Integrar módulo de usuarios completamente
- [ ] Crear endpoints de gestión de usuarios locales
- [ ] Implementar sincronización de roles entre perfiles y usuarios
- [ ] Sistema de logs de auditoría para cambios de permisos

---

## Fase 4: Seguridad Avanzada

### TODOs Críticos
- [ ] Implementar validación de firma de JWT con provider certificates
- [ ] Validación de CSRF en OAuth callbacks
- [ ] Rate limiting en endpoints de autenticación
- [ ] Implementar refresh token rotation
- [ ] Blacklist de tokens para logout

### TODOs Importantes
- [ ] MFA/2FA (opcional al principio)
- [ ] Session timeout automático
- [ ] Encriptación de tokens en BD

---

## Fase 5: Integración Tests y CI/CD

### TODOs Críticos
- [ ] Crear test suite de integración completo
  - [ ] E2E OAuth flow tests (con mocks)
  - [ ] Token refresh flow tests
  - [ ] Role validation tests
  - [ ] Local access validation tests
- [ ] Configurar GitHub Actions para CI/CD
  - [ ] Run all tests on push
  - [ ] Build verification
  - [ ] Code coverage reporting

### TODOs Importantes
- [ ] Configurar SonarQube/quality gates
- [ ] Configurar automated code review
- [ ] Security scanning en pipeline

---

## Fase 6: Monitoreo y Analytics

### TODOs Importantes
- [ ] Logging centralizado de eventos de autenticación
- [ ] Métricas de Oauth (tasas de éxito/fallo por provider)
- [ ] Alertas para patrones de ataque
- [ ] Dashboard de sesiones activas

---

## Transversal: Limitar Endpoints por local_id del Token

### TODOs Críticos
- [x] Filtrar todos los endpoints por el `local_id` del JWT. Un usuario solo debe leer y escribir datos de su local; solo el usuario god puede indicar otro local.
- [x] `ReservaDayResource` toma `localId` de la ruta o del body sin comprobarlo contra el token. Revisar también usuarios, mesas, noticias, menús y parámetros.
- [x] Usar `PaymentsResource` (`verificarLocal`/`localDe`) como referencia para el resto de módulos.
- [x] Revisar `auth/.../AuthResource.java` y `auth/.../resource/AuthResource.java`, que parecen duplicados. (No es duplicado funcional: el primero solo expone `/auth/health`.)
- [x] Tests unitarios de la regla `JwtPrincipal.puedeAccederA` (rechazo entre locales, god, usuario sin local).
- [x] Tests de endpoint de rechazo entre locales en reservas, menús y noticias (H2 en memoria para CI).
- [ ] Tests de endpoint de rechazo entre locales en mesas (turnos, platos, reservas).
- [x] Rechazo entre locales unificado a 404 `NO_ENCONTRADO`/`NOT_FOUND` (mesas, noticias).

---

## Consideraciones Generales

### Convenciones de Código Vigentes
- Usar enum `UserRole` para tipos de roles (evitar strings)
- Usar `@RequiresRole({ROLE1, ROLE2})` para endpoints protegidos
- Error de autorización: "No tienes permisos para acceder a este recurso"
- Error de autenticación: "No autenticado. Por favor inicia sesión"
- Logs en DEBUG para accesos exitosos, en WARN/ERROR para rechazos
- Validación de local_id en endpoint interceptor para datos locales

### Decisiones de Arquitectura
1. **Dos filtros en cascada**:
   - JwtFilter: Valida autenticación (401 Unauthorized)
   - RoleValidationFilter: Valida autorización (403 Forbidden)

2. **Roles en JWT**:
   - Se incluyen en el token para evitar lookups en BD
   - Se actualizan en siguiente login si cambian
   - Se validan cada request

3. **Acceso Local**:
   - Usuarios god pueden acceder a cualquier local
   - Usuarios normales limitados a su local_id
   - Validación centralizada en interceptor

---

## Tracking de Progreso

### Sprint Actual
- **Status**: MVP OAuth2 Completado ✅
- **Tests**: 67/67 Passing
- **Build**: Success
- **Branches**: develop actualizado

### Próximo Sprint (Recomendado)
1. Crear Enum UserRole + @RequiresRole
2. Implementar RoleValidationFilter
3. Escribir 8+ tests de RBAC
4. Integración con OAuthService

**Estimated Duration**: 2-3 sesiones de desarrollo
**Difficulty**: Media
**Dependencies**: Nada (completamente independiente)

---

## Notas Importantes

⚠️ **Recordar al iniciar Fase 2**:
- Los roles deben ser case-insensitive en validaciones
- El endpoint sin @RequiresRole debe permitir cualquier usuario autenticado
- El filtro de roles debe ejecutarse DESPUÉS del filtro de JWT
- Logging detallado de accesos rechazados (importante para debugging)
- Tests deben cubrir: sin auth, con auth pero sin roles, con auth y roles correctos, dios user

📌 **Decisiones que pueden revisarse**:
- Si los roles deben validarse contra BD en cada request (actualmente en JWT)
- Si agregar caché de roles para mejor performance
- Si implementar endpoints para listar permisos del usuario actual
- Si agregar endpoint para validar si usuario tiene permiso antes de hacer acción

---

## Enlaces Útiles

- **Issue de Roles**: [Link cuando se cree en GitHub]
- **PR de Implementación**: [Link cuando se cree PR]
- **Documentación de RBAC**: docs/RBAC_GUIDE.md (TODO crear)
- **Guía de Testing**: docs/RBAC_TESTING_GUIDE.md (TODO crear)

---

**Última actualización**: 2026-11-20
**Responsable**: OAuth2 MVP Team
**Status**: En Revisión para Fase 2
