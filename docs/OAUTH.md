# Login con Google, Facebook y Apple

> **Estado:** implementado pero **nunca probado de extremo a extremo con cuentas reales**. Además, hoy un usuario
> solo puede entrar por OAuth si ya tiene vinculada su cuenta del proveedor, y no hay forma de vincularla
> (ver "Limitaciones conocidas"). Seguimiento en [TODOS.md](TODOS.md), P1.

## Flujo

```
Frontend                         Backend                              Proveedor
   │ GET /api/auth/oauth/{p}/login?dispositivo_id=X                       │
   │──────────────────────────────▶│ emite state (1 uso, 10 min, ligado   │
   │◀── { login_url, state } ──────│ a proveedor y dispositivo)           │
   │ redirige a login_url ────────────────────────────────────────────────▶│
   │◀──────────── vuelve a <frontend>/login/callback/{p}?code=…&state=… ───│
   │ POST /api/auth/oauth/{p}/callback { code, state, dispositivo_id }     │
   │──────────────────────────────▶│ valida state, canjea el code ───────▶│
   │◀── tokens + usuario ──────────│◀──────────── perfil del usuario ─────│
```

- `{p}` es `google`, `facebook` o `apple`.
- La respuesta del callback es igual que la de `POST /api/auth/login`: `accessToken`, `refreshToken`,
  datos del usuario y `permisos`.
- Si el `state` falta, ha caducado, ya se usó o es de otro proveedor o dispositivo, la respuesta es 400
  `STATE_INVALIDO`.
- Si el proveedor rechaza el `code` o el usuario no está registrado, la respuesta es 401 `OAUTH_FALLIDO`.

## Configuración

| Variable | Para qué |
|---|---|
| `ALJAWAS_OAUTH_REDIRECT_BASE_URL` | URL pública del frontend. El proveedor vuelve a `<url>/login/callback/{p}` (por defecto `http://localhost:4321`) |
| `QUARKUS_OIDC_GOOGLE_CLIENT_ID` / `QUARKUS_OIDC_GOOGLE_CREDENTIALS_SECRET` | Credenciales de Google |
| `QUARKUS_OIDC_FACEBOOK_CLIENT_ID` / `QUARKUS_OIDC_FACEBOOK_CREDENTIALS_SECRET` | Credenciales de Facebook |
| `QUARKUS_OIDC_APPLE_CLIENT_ID` / `QUARKUS_OIDC_APPLE_CREDENTIALS_SECRET` | Credenciales de Apple |

Los nombres llevan el prefijo `quarkus.oidc` por herencia, pero no se usa la extensión OIDC de Quarkus: los
clientes son propios (`auth/oauth`). Sin credenciales, el login OAuth falla con 401 `OAUTH_FALLIDO`; el resto
de la aplicación funciona con normalidad.

## Alta en cada proveedor

En los tres, la URI de redirección autorizada es `<ALJAWAS_OAUTH_REDIRECT_BASE_URL>/login/callback/{p}`.
Por ejemplo, en local: `http://localhost:4321/login/callback/google`.

**Google**

1. En [Google Cloud Console](https://console.cloud.google.com), dentro de *APIs y servicios*, configura la
   pantalla de consentimiento con los scopes `openid`, `email` y `profile`.
2. En *Credenciales*, crea un ID de cliente OAuth de tipo *Aplicación web* con la URI de redirección.
3. Copia el ID y el secreto a las variables de Google.

**Facebook**

1. En [Meta for Developers](https://developers.facebook.com), crea una app de tipo consumidor y añade
   *Inicio de sesión con Facebook*.
2. Añade la URI de redirección en *URI de redireccionamiento de OAuth válidos*.
3. El ID y la clave secreta de la app van a las variables de Facebook. Scopes: `public_profile` y `email`.

**Apple**

1. En [Apple Developer](https://developer.apple.com), crea un *Services ID* con *Sign in with Apple*
   activado. Configura el dominio y la URI de redirección.
2. El Services ID es el `client_id`.
3. El secreto de Apple no es fijo: es un JWT firmado con una clave privada de la cuenta, que caduca en 6
   meses como máximo. Hoy se configura a mano (ver limitaciones).

## Limitaciones conocidas

- **Vinculación de cuentas.** El callback solo encuentra al usuario si ya existe un registro en
  `oauth_tokens` para ese proveedor e identificador. Los usuarios se dan de alta por email y nada crea ese
  vínculo, así que el login OAuth no funciona para nadie. Propuesta: vincular por email verificado del
  proveedor con un usuario activo existente.
- **Apple con `email`.** Con el scope `email`, Apple exige `response_mode=form_post`, que hace un POST a la URI
  de redirección y una SPA no puede recibirlo. Hace falta un endpoint del backend que reciba ese POST y
  redirija al frontend con `code` y `state`.
- **Secreto de Apple.** Debería generarlo el backend a partir de la clave privada (team id, key id) en lugar
  de configurarse fijo.
- **Estado en memoria.** El `state` se guarda en memoria, como el limitador de peticiones. Con varias
  instancias del backend, haría falta un almacén compartido.

## Probar sin proveedor

Los tests (`OAuthStateTest`) cubren la emisión y validación del `state` sin llamar a los proveedores: en el
perfil de test sus URLs apuntan a `http://localhost:1`. Para probar el resto del flujo con un token de
desarrollo, `GET /api/auth/test-token` (solo en el perfil `dev`) devuelve un JWT válido.
