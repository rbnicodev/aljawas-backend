# Login con Google, Facebook y Apple

> **Estado:** el flujo completo está cubierto por tests con los proveedores simulados (`LoginOAuthTest`), pero
> **nunca se ha probado con cuentas reales**. Seguimiento en [TODOS.md](TODOS.md), P1.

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
- Si el proveedor rechaza el `code` o no responde, la respuesta es 401 `OAUTH_FALLIDO`.

## Vinculación con el usuario

El login OAuth **nunca crea usuarios**: los da de alta un administrador por email.

1. **Primera vez.** La cuenta del proveedor se vincula con el usuario cuyo email coincide (sin distinguir
   mayúsculas) con el email **verificado** por el proveedor:
   - Google y Apple: `email_verified`.
   - Facebook: solo devuelve el email si está confirmado.
2. **Siguientes veces.** Se reconoce por el identificador del proveedor, aunque el email cambie.
3. **En cada login** se actualizan los tokens del proveedor (una fila por cuenta en `oauth_tokens`).

| Caso | Respuesta |
|---|---|
| El proveedor no da email o no está verificado | 401 `EMAIL_NO_VERIFICADO` |
| Ningún usuario tiene ese email | 401 `USUARIO_NO_REGISTRADO` |
| El usuario está desactivado o bloqueado por un administrador | 401 `USUARIO_NO_DISPONIBLE` |
| El usuario ya tiene vinculada otra cuenta de ese proveedor | 409 `CUENTA_YA_VINCULADA` |

El bloqueo temporal por contraseñas fallidas no impide entrar por OAuth: el proveedor ya ha acreditado
la identidad.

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

- **Desvincular.** No hay endpoint para desvincular una cuenta ni para cambiarla por otra del mismo
  proveedor; hoy habría que borrar la fila de `oauth_tokens`.
- **Apple con `email`.** Con el scope `email`, Apple exige `response_mode=form_post`, que hace un POST a la URI
  de redirección y una SPA no puede recibirlo. Hace falta un endpoint del backend que reciba ese POST y
  redirija al frontend con `code` y `state`.
- **Secreto de Apple.** Debería generarlo el backend a partir de la clave privada (team id, key id) en lugar
  de configurarse fijo.
- **Estado en memoria.** El `state` se guarda en memoria, como el limitador de peticiones. Con varias
  instancias del backend, haría falta un almacén compartido.

## Probar sin proveedor

`OAuthStateTest` cubre la emisión y validación del `state`. `LoginOAuthTest` recorre el flujo completo por
HTTP con los clientes de Google y Apple simulados (`@InjectMock`): vinculación, errores y comprobaciones del
`id_token` de Apple. En el perfil de test, las URLs de los proveedores apuntan a `http://localhost:1`. Para probar el resto del flujo con un token de
desarrollo, `GET /api/auth/test-token` (solo en el perfil `dev`) devuelve un JWT válido.
