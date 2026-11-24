# OAuth2 & JWT Implementation Guide

## Resumen

Este documento describe la implementación de autenticación OAuth2/OIDC con proveedores externos (Google, Facebook, Apple) combinada con JWT interno híbrido.

## Arquitectura

### Opción Implementada: Híbrida (3)

```
Frontend
   ↓
Google/Facebook/Apple OAuth Provider
   ↓
Backend (/auth/oauth/{provider}/callback)
   ↓
Crear/Actualizar Usuario en BD
   ↓
Generar JWT interno + Refresh Token
   ↓
Retornar LoginResponse al Frontend
   ↓
Frontend almacena JWT (localStorage/sessionStorage)
```

**Ventajas:**
- ✅ Mejor experiencia de usuario (login rápido)
- ✅ Control total del backend sobre sesiones
- ✅ Tokens más cortos (mejora rendimiento)
- ✅ Seguridad mejorada (refresh token separado)
- ✅ Facilita multi-dispositivo

## Flujo de Autenticación

### 1. Obtener URL de Login

```bash
GET /api/auth/oauth/google/login
GET /api/auth/oauth/facebook/login
GET /api/auth/oauth/apple/login
```

**Response:**
```json
{
  "login_url": "https://accounts.google.com/o/oauth2/v2/auth?...",
  "state": "uuid-random"
}
```

**Comportamiento Frontend:**
1. Hacer GET a endpoint login
2. Redirigir a `login_url` del proveedor
3. Usuario autoriza
4. Proveedor redirige a `{BASE_URL}/callback?code=...&state=...`

### 2. Callback del Proveedor

```bash
POST /api/auth/oauth/google/callback
Content-Type: application/json

{
  "code": "auth-code-from-google",
  "state": "uuid-de-seguridad",
  "dispositivo_id": "uuid-dispositivo-cliente"
}
```

**Backend:**
1. Validar `state` (previene CSRF)
2. Intercambiar `code` por token con Google/Facebook/Apple
3. Obtener info del usuario del proveedor
4. Crear/actualizar usuario en BD
5. Generar JWT interno + Refresh Token
6. Crear SesiónActiva
7. Retornar LoginResponse

**Response:**
```json
{
  "access_token": "eyJhbGc...",
  "refresh_token": "uuid-refresh-token",
  "token_type": "Bearer",
  "expires_in": 3600,
  "usuario_id": 1,
  "email": "usuario@gmail.com",
  "nombre": "Juan Pérez",
  "local_id": 1,
  "es_god": false
}
```

### 3. Usar JWT en Requests

```bash
GET /api/usuarios/perfil
Authorization: Bearer eyJhbGc...
```

El JWT incluye claims:
```json
{
  "sub": "1",
  "email": "usuario@gmail.com",
  "usuario_id": 1,
  "local_id": 1,
  "es_god": false,
  "permissions": ["reservations.listar", "payments.listar"],
  "dispositivo_id": "uuid-dispositivo",
  "exp": 1234567890
}
```

### 4. Refrescar JWT

Cuando el JWT expira (1 hora), el frontend usa el refresh token:

```bash
POST /api/auth/refresh
Content-Type: application/json

{
  "refresh_token": "uuid-refresh-token",
  "dispositivo_id": "uuid-dispositivo-cliente"
}
```

**Response:**
```json
{
  "access_token": "eyJhbGc...",
  "refresh_token": "uuid-refresh-token",  // Puede ser nuevo
  "token_type": "Bearer",
  "expires_in": 3600
}
```

### 5. Logout

```bash
POST /api/auth/logout
Authorization: Bearer eyJhbGc...
```

Backend:
1. Extrae usuario_id del JWT
2. Revoca todos los refresh tokens del usuario
3. Marca todas las sesiones como terminadas
4. Retorna 200 OK

## Tablas de Base de Datos

### oauth_tokens
Almacena tokens de proveedores externos para poder refrescar JWTs cuando expiran.

| Columna | Tipo | Descripción |
|---------|------|-------------|
| id | SERIAL | PK |
| usuario_id | INTEGER FK | Usuario en BD |
| proveedor | VARCHAR(50) | google, facebook, apple |
| proveedor_usuario_id | VARCHAR(255) | ID del usuario en el proveedor (sub) |
| access_token | TEXT | Token de acceso del proveedor |
| refresh_token | TEXT | Refresh token del proveedor |
| id_token | TEXT | ID token (OpenID Connect) |
| token_type | VARCHAR(50) | Bearer |
| expires_in | INTEGER | Segundos |
| scope | VARCHAR(500) | Permisos otorgados |
| email_proveedor | VARCHAR(255) | Email desde OAuth |
| nombre_proveedor | VARCHAR(255) | Nombre desde OAuth |
| foto_url | VARCHAR(500) | Avatar URL |
| creado_en | TIMESTAMP | Cuando se autenticó |
| actualizado_en | TIMESTAMP | Último refresh |
| expira_en | TIMESTAMP | Expiración del token OAuth |

**Constraints:**
- UNIQUE(usuario_id, proveedor) - Un usuario solo puede conectar una vez por proveedor
- UNIQUE(proveedor, proveedor_usuario_id) - Evita duplicar usuarios del proveedor

### refresh_tokens
Tokens seguros para refrescar el JWT interno sin volver a OAuth.

| Columna | Tipo | Descripción |
|---------|------|-------------|
| id | SERIAL | PK |
| usuario_id | INTEGER FK | Usuario en BD |
| token | TEXT | Token único y seguro |
| dispositivo_id | VARCHAR(255) | Identificador del dispositivo |
| user_agent | TEXT | Navegador/app del cliente |
| ip_address | VARCHAR(45) | IP del cliente |
| creado_en | TIMESTAMP | Cuando se autenticó |
| expira_en | TIMESTAMP | 7 días después |
| ultimo_uso_en | TIMESTAMP | Última vez que se refrescó |
| est_activo | BOOLEAN | true hasta revocación |

**Constraints:**
- UNIQUE(usuario_id, dispositivo_id) - Un dispositivo por usuario
- UNIQUE(token) - Token único

### sesiones_activas
Registra sesiones activas para control multi-dispositivo.

| Columna | Tipo | Descripción |
|---------|------|-------------|
| id | SERIAL | PK |
| usuario_id | INTEGER FK | Usuario en BD |
| dispositivo_id | VARCHAR(255) | Identificador único del dispositivo |
| user_agent | TEXT | Navegador/app |
| ip_address | VARCHAR(45) | IP del cliente |
| navegador | VARCHAR(100) | Chrome, Firefox, Safari, etc. |
| sistema_operativo | VARCHAR(100) | Windows, macOS, Linux, iOS, Android |
| ultimo_jwt_token | TEXT | Último JWT generado |
| est_activa | BOOLEAN | true mientras esté activa |
| iniciado_en | TIMESTAMP | Cuando se autenticó |
| ultima_actividad_en | TIMESTAMP | Último request con este JWT |
| terminado_en | TIMESTAMP | Cuando se cerró sesión |

## Clases del Proyecto

### Models (`auth/src/main/java/com/aljawas/backend/auth/model/`)

**OAuthToken.java**
```java
@Entity
public class OAuthToken extends PanacheEntity {
    Integer usuarioId;
    String proveedor;
    String proveedorUsuarioId;
    String accessToken;
    String refreshToken;
    String idToken;
    // ... más campos
    
    static OAuthToken findByUsuarioAndProveedor(Integer usuarioId, String proveedor)
    static OAuthToken findByProveedorUsuarioId(String proveedor, String proveedorUsuarioId)
    boolean isExpired()
}
```

**RefreshToken.java**
```java
@Entity
public class RefreshToken extends PanacheEntity {
    Integer usuarioId;
    String token;
    String dispositivoId;
    LocalDateTime expiraEn;
    Boolean estActivo;
    
    static RefreshToken findByToken(String token)
    static RefreshToken findByUsuarioAndDispositivo(Integer usuarioId, String dispositivoId)
    boolean isExpired()
    void revoke()
}
```

**SesionActiva.java**
```java
@Entity
public class SesionActiva extends PanacheEntity {
    Integer usuarioId;
    String dispositivoId;
    String userAgent;
    String ipAddress;
    String navegador;
    String sistemaOperativo;
    Boolean estActiva;
    // ... timestamps
    
    void actualizarActividad()
    void terminarSesion()
}
```

### Services (`auth/src/main/java/com/aljawas/backend/auth/service/`)

**JwtService.java**
- `generarJwt()` - Crear JWT interno
- `generarRefreshToken()` - Crear refresh token seguro
- `refrescarJwt()` - Refrescar JWT con refresh token
- `crearSesion()` - Registrar sesión activa
- `terminarTodasLasSesionesDelUsuario()` - Logout de todos dispositivos
- `revocarTodosLosTokelsDelUsuario()` - Revocation completa

**OAuthService.java**
- `procesarCallbackGoogle()` - Manejar callback de Google
- `procesarCallbackFacebook()` - Manejar callback de Facebook
- `procesarCallbackApple()` - Manejar callback de Apple
- `crearOActualizarUsuario()` - Lógica de crear/actualizar usuario
- `generarUrlLogin{Proveedor}()` - Generar URLs de login

### Resources (`auth/src/main/java/com/aljawas/backend/auth/resource/`)

**AuthResource.java**
```java
@Path("/api/auth")
public class AuthResource {
    GET  /oauth/google/login      // Obtener URL login Google
    GET  /oauth/facebook/login    // Obtener URL login Facebook
    GET  /oauth/apple/login       // Obtener URL login Apple
    POST /oauth/google/callback   // Callback de Google
    POST /oauth/facebook/callback // Callback de Facebook
    POST /oauth/apple/callback    // Callback de Apple
    POST /refresh                 // Refrescar JWT
    POST /logout                  // Logout
}
```

## Configuración (application.properties)

```properties
# Google OAuth
quarkus.oidc.google.client-id=${GOOGLE_CLIENT_ID}
quarkus.oidc.google.credentials.secret=${GOOGLE_CLIENT_SECRET}

# Facebook OAuth
quarkus.oidc.facebook.client-id=${FACEBOOK_CLIENT_ID}
quarkus.oidc.facebook.credentials.secret=${FACEBOOK_CLIENT_SECRET}

# Apple OAuth
quarkus.oidc.apple.client-id=${APPLE_CLIENT_ID}
quarkus.oidc.apple.credentials.secret=${APPLE_CLIENT_SECRET}

# JWT Internal
aljawas.jwt.private-key-location=${ALJAWAS_JWT_PRIVATE_KEY_LOCATION:file:${user.home}/.config/aljawas/jwt/private-key.pem}
aljawas.jwt.public-key-location=${ALJAWAS_JWT_PUBLIC_KEY_LOCATION:file:${user.home}/.config/aljawas/jwt/public-key.pem}
aljawas.jwt.issuer=aljawas-backend
aljawas.jwt.audience=aljawas-backend
```

## Configuración de OAuth Providers

### Google
1. Ir a [Google Cloud Console](https://console.cloud.google.com)
2. Crear nuevo proyecto
3. Ir a Credenciales → OAuth 2.0
4. Crear "OAuth 2.0 Client IDs" → Web application
5. Authorized redirect URIs: `http://localhost:8080/api/auth/oauth/google/callback`
6. Copiar Client ID y Client Secret

### Facebook
1. Ir a [Facebook Developers](https://developers.facebook.com)
2. Crear aplicación
3. Producto → Facebook Login → Settings
4. Valid OAuth Redirect URIs: `http://localhost:8080/api/auth/oauth/facebook/callback`
5. Copiar App ID y App Secret

### Apple
1. Ir a [Apple Developer](https://developer.apple.com)
2. Services IDs → Crear nuevo
3. Website URLs: `http://localhost:8080`
4. Registered Domains: `localhost:8080`
5. Crear key privada para Sign In with Apple
6. Copiar Team ID, Service ID, Key ID, Private Key

## Seguridad

✅ **Implementado:**
- CORS configuration (allow frontend origins)
- CSRF protection via state parameter
- JWT con RS256 (asymmetric)
- Refresh tokens con expiration
- Revocation de tokens
- Tracking de sesiones

⚠️ **Importante:**
- Usar HTTPS en producción
- Almacenar secrets en variables de entorno
- Validar IP address y User-Agent en refresh
- Implementar rate limiting en endpoints OAuth
- Limpiar tokens expirados regularmente

## Testing

```bash
# 1. Obtener URL login
curl http://localhost:8080/api/auth/oauth/google/login

# 2. Callback (simulado)
curl -X POST http://localhost:8080/api/auth/oauth/google/callback \
  -H "Content-Type: application/json" \
  -d '{
    "code": "test-code",
    "state": "test-state",
    "dispositivo_id": "device-123"
  }'

# 3. Refrescar JWT
curl -X POST http://localhost:8080/api/auth/refresh \
  -H "Content-Type: application/json" \
  -d '{
    "refresh_token": "...",
    "dispositivo_id": "device-123"
  }'

# 4. Logout
curl -X POST http://localhost:8080/api/auth/logout \
  -H "Authorization: Bearer eyJhbGc..."
```

## Próximas Implementaciones

1. ✅ Modelos de base de datos
2. ✅ JwtService
3. ✅ AuthResource endpoints (skeleton)
4. ⏳ Integración con Google OAuth API
5. ⏳ Integración con Facebook OAuth API
6. ⏳ Integración con Apple OAuth API
7. ⏳ Validación de JWT en endpoints
8. ⏳ Tests unitarios e integración
9. ⏳ Rate limiting
10. ⏳ Limpiar tokens expirados (Job)

## References

- [OAuth 2.0](https://tools.ietf.org/html/rfc6749)
- [OpenID Connect](https://openid.net/specs/openid-connect-core-1_0.html)
- [JWT](https://tools.ietf.org/html/rfc7519)
- [Quarkus OIDC](https://quarkus.io/guides/security-oidc-code-flow-authentication)
- [SmallRye JWT](https://github.com/smallrye/smallrye-jwt)
