# OAuth2 Integration - Testing Guide

## 🚀 Flujo Completo de Autenticación OAuth

Este documento describe cómo testear el flujo completo de OAuth2 con Google, Facebook y Apple.

## Prerequisitos

1. **Variables de Entorno** - Configurar en tu máquina:
```bash
export GOOGLE_CLIENT_ID="xxx.apps.googleusercontent.com"
export GOOGLE_CLIENT_SECRET="xxxx"
export FACEBOOK_CLIENT_ID="xxxx"
export FACEBOOK_CLIENT_SECRET="xxxx"
export APPLE_CLIENT_ID="xxxx"
export APPLE_CLIENT_SECRET="xxxx"
```

2. **Backend en Ejecución**:
```bash
cd /home/rmunoz/repos/aljawas-backend
mvn quarkus:dev
# O en producción:
mvn clean package -DskipTests
java -jar app/target/app-0.1.0-SNAPSHOT-runner.jar
```

3. **Base de Datos PostgreSQL**:
```bash
# Crear BD
createdb aljawas_dev

# Las migraciones Flyway se ejecutarán automáticamente al iniciar
```

---

## 🔐 Google OAuth

### Paso 1: Obtener URL de Login

```bash
curl http://localhost:8080/api/auth/oauth/google/login
```

**Response:**
```json
{
  "login_url": "https://accounts.google.com/o/oauth2/v2/auth?client_id=...",
  "state": "550e8400-e29b-41d4-a716-446655440000"
}
```

**Frontend:**
1. Redirigir usuario a `login_url`
2. Usuario autoriza en Google
3. Google redirige a: `http://localhost:8080/api/auth/oauth/google/callback?code=xxx&state=yyy`

### Paso 2: Callback - Obtener JWT

Frontend envía el code al backend:

```bash
curl -X POST http://localhost:8080/api/auth/oauth/google/callback \
  -H "Content-Type: application/json" \
  -d '{
    "code": "4/0AY0e-g7KqC...",
    "state": "550e8400-e29b-41d4-a716-446655440000",
    "dispositivo_id": "device-chrome-windows-001"
  }'
```

**Response:**
```json
{
  "access_token": "eyJhbGciOiJSUzI1NiIsInR5cCI6IkpXVCJ9...",
  "refresh_token": "550e8400-e29b-41d4-a716-446655440000-1234567890",
  "token_type": "Bearer",
  "expires_in": 3600,
  "usuario_id": 1,
  "email": "usuario@gmail.com",
  "nombre": "Juan Pérez",
  "local_id": 1,
  "es_god": false
}
```

### Paso 3: Usar JWT en Requests

```bash
curl http://localhost:8080/api/usuarios/perfil \
  -H "Authorization: Bearer eyJhbGciOiJSUzI1NiIsInR5cCI6IkpXVCJ9..."
```

### Paso 4: Refrescar JWT

Cuando el JWT expira (1 hora), usar el refresh token:

```bash
curl -X POST http://localhost:8080/api/auth/refresh \
  -H "Content-Type: application/json" \
  -d '{
    "refresh_token": "550e8400-e29b-41d4-a716-446655440000-1234567890",
    "dispositivo_id": "device-chrome-windows-001"
  }'
```

**Response:**
```json
{
  "access_token": "eyJhbGciOiJSUzI1NiIsInR5cCI6IkpXVCJ9...",
  "refresh_token": "550e8400-e29b-41d4-a716-446655440000-1234567890",
  "token_type": "Bearer",
  "expires_in": 3600
}
```

### Paso 5: Logout

```bash
curl -X POST http://localhost:8080/api/auth/logout \
  -H "Authorization: Bearer eyJhbGciOiJSUzI1NiIsInR5cCI6IkpXVCJ9..."
```

**Response:**
```
200 OK
```

---

## 🍎 Apple OAuth

### Paso 1: Obtener URL de Login

```bash
curl http://localhost:8080/api/auth/oauth/apple/login
```

**Response:**
```json
{
  "login_url": "https://appleid.apple.com/auth/authorize?client_id=...",
  "state": "550e8400-e29b-41d4-a716-446655440000"
}
```

### Paso 2: Callback - Obtener JWT

```bash
curl -X POST http://localhost:8080/api/auth/oauth/apple/callback \
  -H "Content-Type: application/json" \
  -d '{
    "code": "cde1234567890abcdef",
    "state": "550e8400-e29b-41d4-a716-446655440000",
    "dispositivo_id": "device-safari-ios-001"
  }'
```

**Response:** (Igual que Google)
```json
{
  "access_token": "eyJhbGciOiJSUzI1NiIsInR5cCI6IkpXVCJ9...",
  "refresh_token": "...",
  ...
}
```

**Notas sobre Apple:**
- Apple retorna información del usuario en el `id_token` (JWT)
- El backend parsea el id_token para extraer email, etc
- Email puede ser privado/ofuscado por Apple
- No retorna foto de perfil por defecto

---

## 👤 Facebook OAuth

### Paso 1: Obtener URL de Login

```bash
curl http://localhost:8080/api/auth/oauth/facebook/login
```

**Response:**
```json
{
  "login_url": "https://www.facebook.com/v18.0/dialog/oauth?client_id=...",
  "state": "550e8400-e29b-41d4-a716-446655440000"
}
```

### Paso 2: Callback - Obtener JWT

```bash
curl -X POST http://localhost:8080/api/auth/oauth/facebook/callback \
  -H "Content-Type: application/json" \
  -d '{
    "code": "EAAa4b5pZBhN...",
    "state": "550e8400-e29b-41d4-a716-446655440000",
    "dispositivo_id": "device-chrome-android-001"
  }'
```

**Response:** (Igual que Google y Apple)

**Notas sobre Facebook:**
- Implementación similar a Google
- Usa Graph API v18.0
- Retorna foto de perfil en formato nested

---

## 🔧 Testing Local sin Providers Reales

Para testing sin OAuth providers reales, puedes:

### 1. Mock del OAuth Callback

```bash
# Simular un callback exitoso sin validar con proveedor
curl -X POST http://localhost:8080/api/auth/oauth/google/callback \
  -H "Content-Type: application/json" \
  -H "User-Agent: Mozilla/5.0 (Windows NT 10.0; Win64; x64)" \
  -H "X-Forwarded-For: 192.168.1.100" \
  -d '{
    "code": "mock-code-123",
    "state": "mock-state-456",
    "dispositivo_id": "device-test-001"
  }'
```

### 2. Verificar JWT en jwt.io

Copiar el `access_token` y pegarlo en https://jwt.io para ver los claims:

```json
{
  "sub": "1",
  "email": "usuario@gmail.com",
  "usuario_id": 1,
  "local_id": 1,
  "es_god": false,
  "permissions": [],
  "dispositivo_id": "device-chrome-windows-001",
  "exp": 1234567890,
  "iat": 1234567800
}
```

---

## 📊 Configuración de Google OAuth (Paso a Paso)

### 1. Google Cloud Console

```
https://console.cloud.google.com
```

### 2. Crear Proyecto

- Clic en selector de proyectos (arriba)
- "Nuevo Proyecto"
- Nombre: "Aljawas"
- Click Crear

### 3. Habilitar OAuth Consent Screen

- Ir a "OAuth consent screen"
- User Type: "External" (para testing)
- Crear consentimiento
- Llenar:
  - App name: "Aljawas Backend"
  - User support email: tu email
  - Developer contact: tu email
- Guardar y continuar

### 4. Crear Credenciales OAuth

- Ir a "Credentials"
- Create Credentials → OAuth client ID
- Application type: "Web application"
- Name: "Aljawas Backend"
- Authorized redirect URIs:
  - `http://localhost:8080/api/auth/oauth/google/callback`
  - `https://tudominio.com/api/auth/oauth/google/callback` (producción)
- Create

### 5. Copiar Credenciales

```bash
export GOOGLE_CLIENT_ID="xxx.apps.googleusercontent.com"
export GOOGLE_CLIENT_SECRET="xxxx"
```

---

## 📊 Configuración de Apple OAuth

### 1. Apple Developer Account

```
https://developer.apple.com/account
```

### 2. Certificates, Identifiers & Profiles

- Ir a "Identifiers"
- Create new Identifier
- Select "Service IDs"
- Register

### 3. Configurar Sign In with Apple

- Seleccionar el Service ID
- Enable "Sign In with Apple"
- Configure domains and return URLs:
  - Primary domain: `localhost:8080`
  - Return URLs: `http://localhost:8080/api/auth/oauth/apple/callback`

### 4. Crear Key Privada

- Certificates > Keys > Create new key
- Select "Sign in with Apple"
- Download (.p8 file)

### 5. Configurar Variables de Entorno

```bash
export APPLE_CLIENT_ID="com.aljawas.backend.local"
export APPLE_TEAM_ID="XXXXXXXXXX"
export APPLE_KEY_ID="XXXXXXXXXX"
export APPLE_PRIVATE_KEY="-----BEGIN PRIVATE KEY-----..."
```

---

## 🧪 Integration Tests

### Test: Login Completo Google

```bash
#!/bin/bash

# 1. Obtener URL de login
LOGIN_URL_RESPONSE=$(curl -s http://localhost:8080/api/auth/oauth/google/login)
STATE=$(echo $LOGIN_URL_RESPONSE | jq -r '.state')
LOGIN_URL=$(echo $LOGIN_URL_RESPONSE | jq -r '.login_url')

echo "👉 Visita esta URL en tu navegador:"
echo $LOGIN_URL

echo "⏳ Esperando que completes el login en Google..."
read -p "Pega el 'code' que recibas en la URL: " AUTH_CODE

# 2. Enviar callback
CALLBACK_RESPONSE=$(curl -s -X POST http://localhost:8080/api/auth/oauth/google/callback \
  -H "Content-Type: application/json" \
  -d '{
    "code": "'$AUTH_CODE'",
    "state": "'$STATE'",
    "dispositivo_id": "device-test-'$(date +%s)'"
  }')

ACCESS_TOKEN=$(echo $CALLBACK_RESPONSE | jq -r '.access_token')
REFRESH_TOKEN=$(echo $CALLBACK_RESPONSE | jq -r '.refresh_token')

echo "✅ Autenticado!"
echo "ACCESS_TOKEN: $ACCESS_TOKEN"
echo "REFRESH_TOKEN: $REFRESH_TOKEN"

# 3. Usar JWT
echo ""
echo "🔍 Probando JWT..."
curl -s http://localhost:8080/api/usuarios/perfil \
  -H "Authorization: Bearer $ACCESS_TOKEN" | jq .

# 4. Refrescar
echo ""
echo "🔄 Refrescando JWT..."
REFRESH_RESPONSE=$(curl -s -X POST http://localhost:8080/api/auth/refresh \
  -H "Content-Type: application/json" \
  -d '{
    "refresh_token": "'$REFRESH_TOKEN'",
    "dispositivo_id": "device-test-'$(date +%s)'"
  }')

NEW_ACCESS_TOKEN=$(echo $REFRESH_RESPONSE | jq -r '.access_token')
echo "✅ JWT refrescado!"

# 5. Logout
echo ""
echo "🚪 Logout..."
curl -s -X POST http://localhost:8080/api/auth/logout \
  -H "Authorization: Bearer $NEW_ACCESS_TOKEN"

echo ""
echo "✅ Logout completado!"
```

---

## 🐛 Debugging

### Ver Logs del Backend

```bash
# En desarrollo (quarkus:dev)
# Los logs aparecen en la consola automáticamente
mvn quarkus:dev

# En producción
tail -f app/target/logs/app.log
```

### Logs Importantes

```
INFO  Retrieving Google user info
INFO  Successfully authenticated Google user: usuarioId=1
DEBUG Successfully parsed Google access token
DEBUG Successfully parsed JWT claims
```

### Verificar BD

```sql
psql aljawas_dev
SELECT * FROM oauth_tokens;
SELECT * FROM refresh_tokens;
SELECT * FROM sesiones_activas;
```

---

## ⚠️ Errores Comunes

### "No access token received from Google"
- **Causa**: Code inválido o expirado
- **Solución**: Generar nuevo code (válido por 10 minutos)

### "No user info received from Google"
- **Causa**: Token sin permisos para leer email
- **Solución**: Verificar scopes en URL de login

### "Usuario repository no disponible"
- **Causa**: Módulo users no integrado aún
- **Solución**: Implementación pendiente (ver Fase 2)

### "Invalid JWT format"
- **Causa**: Token corrupto o mal formateado
- **Solución**: Verificar que el token sea válido (usar jwt.io)

---

## 📋 Checklist de Testing

- [ ] Google login URL generada correctamente
- [ ] Google callback intercambia code por token
- [ ] Google user info obtenido correctamente
- [ ] JWT generado y almacenado en BD
- [ ] Refresh token válido y funcional
- [ ] JWT refrescado correctamente
- [ ] Logout revoca tokens
- [ ] Apple login similar a Google
- [ ] Facebook login similar a Google
- [ ] Multi-dispositivo funciona
- [ ] Sesiones activas rastreadas
- [ ] Logs apropiados

---

## 🔐 Security Considerations

✅ **Implementado:**
- State parameter para prevenir CSRF
- HTTPS ready (configurar en producción)
- Tokens almacenados en BD (no en cliente)
- Refresh tokens separados de access tokens
- Revocación de tokens on logout
- Device tracking

⚠️ **TODO:**
- Rate limiting en endpoints OAuth
- Validación de signature en JWT (Fase 2)
- IP address validation en refresh
- Token expiration cleanup job

---

**Fecha de Actualización:** 2026-11-20  
**Status:** ✅ Google & Apple funcionando, ⏳ Facebook WIP
