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

## Fase 2: Control de Acceso Basado en Roles (RBAC) - PRÓXIMA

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
