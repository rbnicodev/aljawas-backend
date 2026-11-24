# @RequiresRole - Especificación de Anotación de Autorización

> ⚠️ **Estado: superado.** La autorización ahora se expresa con `@Secure(permissions = {...})` (códigos de `permisos.codigo`, constantes en `auth/.../annotation/Permisos.java`). El JWT lleva el claim `permissions`, no `roles`. El modelo es Usuario N:1 Perfil, Perfil N:M Rol, Rol N:M Permiso. Lo que sigue describe el diseño anterior basado en roles y se conserva como referencia histórica.

## 📌 Propósito

La anotación `@RequiresRole` es un decorador de métodos/clases que permite especificar qué roles tienen acceso a un endpoint REST. Funciona en conjunto con el `RoleValidationFilter` para validar permisos antes de ejecutar la lógica del endpoint.

---

## 🔧 Especificación Técnica

### Ubicación de Archivo
```
auth/src/main/java/com/aljawas/backend/auth/annotation/RequiresRole.java
```

### Código de la Anotación
```java
package com.aljawas.backend.auth.annotation;

import java.lang.annotation.*;
import com.aljawas.backend.auth.enums.UserRole;

/**
 * Anotación para proteger endpoints REST.
 * Especifica qué roles tienen acceso a un método.
 * 
 * Se usa a nivel de método o clase.
 * Si se define en ambos, el método tiene prioridad.
 * 
 * Validación lógica: OR (el usuario necesita al menos UNO de los roles especificados)
 * 
 * Ejemplos:
 *   @RequiresRole({USUARIO})                    // Solo USUARIO
 *   @RequiresRole({TESORERO, ADMINISTRADOR})    // TESORERO O ADMINISTRADOR
 *   @RequiresRole(godOnly = true)               // Solo GOD
 * 
 * @author Aljawas Backend Team
 * @version 1.0
 */
@NameBinding
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.METHOD})
public @interface RequiresRole {
    
    /**
     * Array de roles permitidos.
     * Lógica: OR (el usuario debe tener AL MENOS UNO de estos roles)
     * 
     * Default: array vacío (si es vacío y godOnly=false, permite cualquier usuario autenticado)
     * 
     * @return roles requeridos
     */
    UserRole[] value() default {};
    
    /**
     * Si es true, solo el usuario GOD puede acceder.
     * Esta validación tiene prioridad sobre value().
     * 
     * Default: false
     * 
     * @return true si solo GOD puede acceder
     */
    boolean godOnly() default false;
}
```

---

## 📚 Enum UserRole

### Ubicación de Archivo
```
auth/src/main/java/com/aljawas/backend/auth/enums/UserRole.java
```

### Código del Enum
```java
package com.aljawas.backend.auth.enums;

/**
 * Enum con todos los roles del sistema.
 * Cada rol define nivel de acceso y responsabilidades.
 * 
 * Jerarquía (de menor a mayor permisos):
 *   USUARIO < TESORERO, NOTICIAS, MENUS < ADMINISTRADOR < GOD
 * 
 * Notas:
 * - Un usuario puede tener MÚLTIPLES roles (excepto GOD)
 * - GOD es especial: acceso total a todo sin restricciones de local
 * - Otros usuarios: acceso limitado a su local (excepto GOD)
 * - Los roles TESORERO, NOTICIAS, MENUS incluyen permisos de USUARIO
 */
public enum UserRole {
    
    /**
     * Usuario estándar - Permisos básicos
     * Permite:
     *   - Ver perfil propio
     *   - Listar reservas de su local
     *   - Ver noticias publicadas
     *   - Ver menús
     *   - Ver saldo/historial de pagos (propio)
     * 
     * Prohíbe:
     *   - Crear/editar noticias
     *   - Cambiar precios de menús
     *   - Acceder a datos de otros usuarios
     */
    USUARIO("usuario", "Usuario estándar"),
    
    /**
     * Tesorero - Gestión de pagos
     * Incluye permisos de USUARIO +
     * Permite:
     *   - Crear/listar/editar pagos
     *   - Ver saldo de cualquier usuario del local
     *   - Generar reportes de pagos
     * 
     * Prohíbe:
     *   - Cambiar precios
     *   - Gestionar noticias
     *   - Acceder a otros locales
     */
    TESORERO("tesorero", "Gestión de pagos y tesorería"),
    
    /**
     * Noticias - Gestión de boletín
     * Incluye permisos de USUARIO +
     * Permite:
     *   - Crear/editar/publicar noticias
     *   - Gestionar boletín del local
     * 
     * Prohíbe:
     *   - Cambiar precios
     *   - Gestionar pagos
     *   - Acceder a otros locales
     */
    NOTICIAS("noticias", "Gestión de noticias y boletín"),
    
    /**
     * Menús - Gestión de menús
     * Incluye permisos de USUARIO +
     * Permite:
     *   - Crear/editar/eliminar menús
     *   - Cambiar precios
     *   - Marcar disponibilidad
     * 
     * Prohíbe:
     *   - Gestionar noticias
     *   - Gestionar pagos
     *   - Acceder a otros locales
     */
    MENUS("menus", "Gestión de menús y precios"),
    
    /**
     * Administrador Local - Admin del local
     * Incluye permisos de USUARIO +
     * Permite:
     *   - Acceso total a datos de su local
     *   - Crear/editar usuarios
     *   - Gestionar reservas
     *   - Todo lo de TESORERO, NOTICIAS, MENUS
     * 
     * Prohíbe:
     *   - Acceder a otros locales
     *   - Cambiar configuración global
     *   - Acceder a datos de SUPER ADMIN
     */
    ADMINISTRADOR("administrador", "Administrador del local"),
    
    /**
     * GOD - Super administrador global
     * Permite:
     *   - Acceso TOTAL a TODO
     *   - Acceso a múltiples locales simultáneamente
     *   - Crear/editar locales
     *   - Crear/editar usuarios en cualquier local
     *   - Cambiar configuración del sistema
     *   - Ver/editar roles y permisos
     *   - Ver logs de auditoría
     * 
     * Especial:
     *   - No tiene restricción de local
     *   - Siempre puede acceder (ignora validación de roles)
     */
    GOD("god", "Super administrador global del sistema");
    
    private final String codigo;
    private final String descripcion;
    
    UserRole(String codigo, String descripcion) {
        this.codigo = codigo;
        this.descripcion = descripcion;
    }
    
    public String getCodigo() {
        return codigo;
    }
    
    public String getDescripcion() {
        return descripcion;
    }
    
    /**
     * Obtener enum por código (case-insensitive)
     */
    public static UserRole fromCodigo(String codigo) {
        if (codigo == null) return null;
        for (UserRole role : values()) {
            if (role.codigo.equalsIgnoreCase(codigo)) {
                return role;
            }
        }
        return null;
    }
    
    @Override
    public String toString() {
        return codigo;
    }
}
```

---

## 🔄 RoleValidationFilter

### Ubicación de Archivo
```
auth/src/main/java/com/aljawas/backend/auth/filter/RoleValidationFilter.java
```

### Especificación de Comportamiento

**Propósito**: Validar que el usuario tiene uno de los roles requeridos antes de ejecutar el endpoint.

**Ejecución**:
1. Se ejecuta DESPUÉS del JwtFilter (asume usuario autenticado)
2. Se ejecuta ANTES del método del endpoint
3. Valida presencia y valor de `@RequiresRole`

**Lógica de Validación**:

```
SI endpoint NO tiene @RequiresRole
  → PERMITIR (cualquier usuario autenticado)

SI endpoint tiene @RequiresRole(godOnly = true)
  → SI usuario es GOD
    → PERMITIR
  → SINO
    → RETORNAR 403 Forbidden

SI endpoint tiene @RequiresRole({ROLE1, ROLE2, ...})
  → SI usuario es GOD
    → PERMITIR (GOD siempre tiene acceso)
  → SI usuario tiene ALMENOS UNO de los roles
    → PERMITIR
  → SINO
    → RETORNAR 403 Forbidden
```

### Código Esqueleto
```java
package com.aljawas.backend.auth.filter;

import java.io.IOException;
import javax.ws.rs.container.ContainerRequestContext;
import javax.ws.rs.container.ContainerRequestFilter;
import javax.ws.rs.core.Response;
import javax.ws.rs.ext.Provider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.aljawas.backend.auth.annotation.RequiresRole;
import com.aljawas.backend.auth.enums.UserRole;
import com.aljawas.backend.auth.dto.JwtPayload;
import com.aljawas.backend.auth.exception.ForbiddenAccessException;

/**
 * Filter para validación de roles en endpoints.
 * 
 * Se ejecuta DESPUÉS de JwtFilter (autenticación).
 * Valida que el usuario tenga los roles requeridos.
 * 
 * Respuesta en caso de falta de permisos: 403 Forbidden
 */
@Provider
@RequiresRole  // NameBinding para aplicar a métodos con @RequiresRole
public class RoleValidationFilter implements ContainerRequestFilter {
    
    private static final Logger LOG = LoggerFactory.getLogger(RoleValidationFilter.class);
    
    @Override
    public void filter(ContainerRequestContext requestContext) throws IOException {
        // 1. Obtener método del endpoint
        // 2. Verificar si tiene @RequiresRole
        // 3. Si no tiene, permitir y retornar
        // 4. Si tiene:
        //    - Obtener JwtPayload del SecurityContext
        //    - Validar roles
        //    - Retornar 403 si no tiene permisos
        
        // PSEUDOCODIGO:
        /*
        RequiresRole annotation = obtenerAnnotation(metodo);
        
        if (annotation == null) {
            return;  // Permitir
        }
        
        JwtPayload payload = SecurityContext.getUserPrincipal();
        
        if (annotation.godOnly()) {
            if (!payload.isGod()) {
                lanzar403Forbidden("Solo GOD puede acceder");
            }
            return;  // Permitir
        }
        
        UserRole[] rolesRequeridos = annotation.value();
        
        if (payload.isGod()) {
            return;  // Permitir (GOD siempre tiene acceso)
        }
        
        boolean tieneRol = false;
        for (UserRole rol : rolesRequeridos) {
            if (payload.hasRole(rol)) {
                tieneRol = true;
                break;
            }
        }
        
        if (!tieneRol) {
            lanzar403Forbidden("No tienes los roles requeridos");
        }
        */
    }
    
    private void lanzar403Forbidden(String message) {
        // Retornar Response 403 con JSON:
        // {
        //   "success": false,
        //   "error": "FORBIDDEN",
        //   "message": "No tienes permisos para acceder a este recurso",
        //   "requiredRoles": ["ADMINISTRADOR", "TESORERO"],
        //   "userRoles": ["USUARIO"]
        // }
    }
}
```

---

## 📋 Ejemplos de Uso

### Ejemplo 1: Endpoint para Tesorero/Admin/GOD
```java
@GET
@Path("/api/payments")
@RequiresRole({UserRole.TESORERO, UserRole.ADMINISTRADOR})
public ApiResponse<List<PagoResponseDto>> listPayments() {
    // Solo usuarios con rol TESORERO o ADMINISTRADOR (o GOD)
    // pueden acceder
    return ApiResponse.success(payments);
}
```

### Ejemplo 2: Solo GOD
```java
@DELETE
@Path("/api/admin/locales/{id}")
@RequiresRole(godOnly = true)
public ApiResponse<Void> deleteLocale(@PathParam("id") Integer localeId) {
    // Solo GOD puede eliminar locales
    return ApiResponse.success();
}
```

### Ejemplo 3: Cualquier usuario autenticado
```java
@GET
@Path("/api/users/{id}")
// NO tiene @RequiresRole, pero tiene @Authenticated (en JwtFilter)
public ApiResponse<UsuarioResponseDto> getUser(@PathParam("id") Integer userId) {
    // Cualquier usuario autenticado puede acceder
    return ApiResponse.success(user);
}
```

### Ejemplo 4: Multiple roles
```java
@POST
@Path("/api/noticias")
@RequiresRole({UserRole.NOTICIAS, UserRole.ADMINISTRADOR, UserRole.GOD})
public ApiResponse<NoticiaResponseDto> createNoticia(CreateNoticiaDto dto) {
    // Usuario puede ser NOTICIAS O ADMINISTRADOR O GOD
    return ApiResponse.success(noticia);
}
```

### Ejemplo 5: A nivel de clase
```java
@Path("/api/admin")
@RequiresRole({UserRole.ADMINISTRADOR})
public class AdminResource {
    
    @GET
    @Path("/users")
    public ApiResponse<List<UsuarioResponseDto>> listUsers() {
        // Hereda @RequiresRole de la clase
        return ApiResponse.success(users);
    }
    
    @POST
    @Path("/users")
    @RequiresRole(godOnly = true)  // Sobrescribe: solo GOD
    public ApiResponse<UsuarioResponseDto> createUser(CreateUsuarioDto dto) {
        // Este método requiere GOD, no ADMINISTRADOR
        return ApiResponse.success(user);
    }
}
```

---

## 🧪 Tests Unitarios

### Ubicación
```
auth/src/test/java/com/aljawas/backend/auth/filter/RoleValidationFilterTest.java
```

### Casos de Prueba

#### Test 1: Usuario sin roles no puede acceder
```java
@Test
void testUserWithoutRequiredRole_Returns403() {
    // Given: usuario con rol USUARIO
    // When: intenta acceder a endpoint que requiere TESORERO
    // Then: retorna 403 Forbidden con mensaje
}
```

#### Test 2: Usuario con rol correcto sí puede acceder
```java
@Test
void testUserWithRequiredRole_Returns200() {
    // Given: usuario con rol TESORERO
    // When: accede a endpoint que requiere TESORERO
    // Then: ejecuta el endpoint normalmente (retorna 200)
}
```

#### Test 3: GOD siempre puede acceder
```java
@Test
void testGodUserAlwaysHasAccess() {
    // Given: usuario con rol GOD
    // When: intenta acceder a cualquier endpoint (incluso godOnly=true)
    // Then: siempre retorna 200
}
```

#### Test 4: Endpoint sin @RequiresRole permite cualquier autenticado
```java
@Test
void testEndpointWithoutAnnotation_AllowsAnyAuthenticated() {
    // Given: usuario con rol USUARIO
    // When: accede a endpoint sin @RequiresRole
    // Then: retorna 200 (permitido)
}
```

#### Test 5: godOnly=true solo para GOD
```java
@Test
void testGodOnlyAnnotation_OnlyGodHasAccess() {
    // Given: usuario sin ser GOD
    // When: intenta acceder a endpoint con @RequiresRole(godOnly=true)
    // Then: retorna 403 Forbidden
}
```

#### Test 6: OR logic con múltiples roles
```java
@Test
void testMultipleRoles_ORLogic() {
    // Given: usuario con rol NOTICIAS
    // When: accede a endpoint que requiere {TESORERO, NOTICIAS}
    // Then: retorna 200 (tiene al menos uno)
}
```

#### Test 7: Validación case-insensitive de roles
```java
@Test
void testRoleValidation_CaseInsensitive() {
    // Given: rol en JWT como "usuario"
    // When: endpoint requiere UserRole.USUARIO
    // Then: validación funciona correctamente
}
```

#### Test 8: Error response con estructura correcta
```java
@Test
void testErrorResponse_Structure() {
    // Given: usuario sin permisos
    // When: accede a endpoint protegido
    // Then: response contiene:
    //   - success: false
    //   - error: "FORBIDDEN"
    //   - requiredRoles
    //   - userRoles
}
```

---

## 🔐 Integración con JWT

### En JwtService.generarJwt()
```java
public String generarJwt(Integer usuarioId, String email, Integer localId,
                        Boolean esGod, Set<UserRole> roles, String dispositivoId) {
    // ...crear claims...
    
    // Agregar roles
    List<String> rolesList = roles.stream()
        .map(UserRole::getCodigo)
        .collect(Collectors.toList());
    
    claims.put("roles", rolesList);
    claims.put("isGod", esGod);
    
    // ...crear token...
}
```

### En JwtPayload
```java
public class JwtPayload {
    // ... otros campos ...
    private Set<UserRole> roles;
    private Boolean isGod;
    
    // Helper methods
    public boolean hasRole(UserRole role) {
        return roles != null && roles.contains(role);
    }
    
    public boolean hasAnyRole(UserRole... rolesArray) {
        if (roles == null) return false;
        for (UserRole role : rolesArray) {
            if (roles.contains(role)) return true;
        }
        return false;
    }
    
    public boolean isGod() {
        return Boolean.TRUE.equals(isGod);
    }
}
```

---

## 📊 Tabla de Compatibilidad

| Rol | Acceso Usuarios | Reservas | Noticias | Menús | Pagos | Admin |
|-----|-----------------|----------|----------|-------|-------|-------|
| USUARIO | Listar | Ver/Crear | Ver | Ver | Ver propio | ❌ |
| TESORERO | Listar | Ver/Crear | Ver | Ver | ✅ Full | ❌ |
| NOTICIAS | Listar | Ver/Crear | ✅ Full | Ver | Ver | ❌ |
| MENUS | Listar | Ver/Crear | Ver | ✅ Full | Ver | ❌ |
| ADMINISTRADOR | ✅ Full | ✅ Full | ✅ Full | ✅ Full | ✅ Full | Local |
| GOD | ✅ Full | ✅ Full | ✅ Full | ✅ Full | ✅ Full | ✅ Full |

---

## ⚙️ Prioridad de Configuración

1. **Anotación en método** > Anotación en clase
2. **godOnly=true** > lista de roles
3. **Validación en filter** > No hacer nada en endpoint

```
Precedencia:
  Método @RequiresRole(godOnly=true) > 
  Método @RequiresRole({ROLES}) > 
  Clase @RequiresRole({ROLES}) > 
  Nada (permitir autenticado)
```

---

## 🚨 Error Handling

### Respuesta 403 Forbidden
```json
{
  "success": false,
  "error": "FORBIDDEN",
  "message": "No tienes permisos para acceder a este recurso",
  "timestamp": "2026-11-20T10:30:00Z",
  "details": {
    "requiredRoles": ["TESORERO", "ADMINISTRADOR"],
    "userRoles": ["USUARIO"],
    "endpoint": "POST /api/payments"
  }
}
```

### Respuesta 401 Unauthorized (sin JWT)
```json
{
  "success": false,
  "error": "UNAUTHORIZED",
  "message": "No autenticado. Por favor inicia sesión",
  "timestamp": "2026-11-20T10:30:00Z"
}
```

---

## 📝 Notas de Implementación

1. **Performance**: Los roles están en JWT, no se consultan a BD en cada request
2. **Seguridad**: Validación se hace antes de ejecutar lógica del endpoint
3. **Logging**: Intentos fallidos deben registrarse para auditoría
4. **Consistencia**: Usar siempre enum UserRole, nunca strings
5. **Testing**: Cada endpoint con @RequiresRole debe tener tests de autorización

---

**Versión**: 1.0  
**Fecha**: 2026-11-20  
**Status**: Especificación completa lista para implementación
