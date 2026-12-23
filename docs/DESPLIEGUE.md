# Despliegue en producción

Todo gratis y siempre encendido:

| Pieza | Dónde | Coste |
|---|---|---|
| Frontend (`reserva-app`) | Firebase Hosting, proyecto propio `aljawas-app` | Gratis (plan Spark) |
| Backend + Postgres + fotos | Máquina virtual Oracle Cloud Always Free (Ampere, 2 OCPU, 12 GB) con Docker Compose | Gratis |
| HTTPS de la API | Caddy (certificado de Let's Encrypt automático) | Gratis |
| Dominio de la API | Subdominio de DuckDNS, p. ej. `aljawas-api.duckdns.org` | Gratis |
| Imágenes Docker | GitHub Container Registry (repo público) | Gratis |
| Correo saliente | Brevo (300 correos al día) u otro SMTP | Gratis |
| Copias fuera del servidor | rclone a Google Drive u Oracle Object Storage | Gratis |

```
Móvil ──► https://aljawas-app.web.app          (Firebase: la app nueva)
      └─► https://aljawas-api.duckdns.org/api  (Oracle: Caddy ─► backend ─► Postgres, fotos en disco)
```

**La app antigua no se toca.** Sigue en su proyecto de Firebase (`aljawas-a3504.web.app`) mientras los socios se van
registrando en la nueva. La nueva tiene su propio proyecto (`aljawas-app`), así que su despliegue no tiene permisos
sobre la antigua. Cuando ya nadie use la antigua, se puede redirigir a la nueva.

Los archivos del servidor están en [`deploy/`](../deploy): `docker-compose.yml`, `Caddyfile`, `.env.example` y los
scripts `inicializar.sh`, `actualizar.sh`, `copia-seguridad.sh`, `restaurar.sh` y `esperar-backend.sh`.

## 1. Cuenta de Oracle Cloud

1. Alta en <https://signup.cloud.oracle.com>. Pide tarjeta para verificar la identidad; no cobra mientras no se pase
   del plan gratuito.
2. **Región de origen**: una europea (Madrid, Marsella, Fráncfort...). No se puede cambiar después. Si al crear la
   máquina dice que no hay capacidad ARM, se reintenta otro día o en otro dominio de disponibilidad.
3. **Recomendado: pasar a «Pay As You Go»** (Facturación → Actualizar cuenta). Lo gratuito sigue siendo gratis, y
   Oracle deja de recuperar las máquinas gratuitas que pasan 7 días casi sin uso, que es justo lo que le puede pasar a
   una peña. Crea a la vez un **presupuesto con alerta a 1 €** (Facturación → Presupuestos) para enterarte de cualquier
   cargo.

## 2. La máquina virtual

1. Compute → Instancias → Crear:
   - Imagen **Ubuntu 24.04** (aarch64).
   - Forma **VM.Standard.A1.Flex**, 2 OCPU y 12 GB.
   - Volumen de arranque de 100 GB (el gratuito llega a 200 GB en total).
   - Tu clave SSH pública.
2. Redes → la VCN de la instancia → IP pública **reservada** (gratis, una), para que no cambie nunca.
3. Lista de seguridad de la subred → reglas de entrada: TCP 80 y 443 desde `0.0.0.0/0` (y UDP 443 para HTTP/3).
4. Dentro de la máquina (`ssh ubuntu@IP`). Las imágenes de Ubuntu de Oracle traen el cortafuegos cerrado salvo SSH:

   ```bash
   sudo iptables -I INPUT 6 -p tcp -m multiport --dports 80,443 -j ACCEPT
   sudo iptables -I INPUT 6 -p udp --dport 443 -j ACCEPT
   sudo netfilter-persistent save
   sudo apt update && sudo apt -y upgrade
   sudo apt -y install docker.io docker-compose-v2 rclone git
   sudo usermod -aG docker ubuntu   # salir y volver a entrar
   ```

## 3. Dominio de la API (DuckDNS)

1. Entra en <https://www.duckdns.org> y crea el subdominio (p. ej. `aljawas-api`).
2. Ponle la IP reservada de la máquina. Como no cambia, no hace falta programa de actualización.

## 4. Correo saliente (Brevo)

1. Cuenta gratuita en <https://www.brevo.com>.
2. Verifica el remitente (o un dominio, si algún día hay uno propio).
3. Genera la clave SMTP: SMTP y API → SMTP. Son los `QUARKUS_MAILER_USERNAME` / `PASSWORD` del `.env`.

Sin correo la app funciona, pero no se envían los enlaces de acceso de los socios nuevos ni los de «¿Has olvidado la
contraseña?».

## 5. Proyecto de Firebase para la app nueva

1. En la consola de Firebase, crea el proyecto `aljawas-app` (Analytics no hace falta). Su web es
   `https://aljawas-app.web.app`. Si el ID del proyecto sale distinto, cámbialo en dos sitios:
   - `reserva-app/.firebaserc` y `projectId` en `reserva-app/.github/workflows/cd.yml`;
   - las URLs del `.env` del servidor.
2. Desde `reserva-app`, ejecuta `npx firebase-tools login` y después `npx firebase-tools init hosting:github`, con el
   repo `rbnicodev/reserva-app`. Crea la cuenta de servicio y la guarda en GitHub como
   `FIREBASE_SERVICE_ACCOUNT_ALJAWAS_APP`. A las preguntas de crear workflows de build y despliegue, responde **No**:
   ya existen.

## 6. Primera publicación de las imágenes

El servidor descarga el backend de GHCR. La imagen aparece la primera vez que el CD se ejecuta en `master` (sección 9).
Después, en GitHub → tu perfil → Packages → `aljawas-backend` → Package settings, pon la visibilidad en **Public**, para
que el servidor la descargue sin credenciales. Solo se hace una vez.

## 7. Arranque

```bash
git clone https://github.com/rbnicodev/aljawas-backend.git ~/aljawas-backend
cd ~/aljawas-backend/deploy
./inicializar.sh tu@correo.es "Tu Nombre" "Nombre de la asociación"   # 1.ª vez: crea .env y para
nano .env                                                               # dominio, correo, RCLONE_DESTINO
./inicializar.sh tu@correo.es "Tu Nombre" "Nombre de la asociación"   # 2.ª vez: arranca todo
```

La segunda ejecución:

- genera las claves JWT en `claves/` (no se tocan nunca más: cambiarlas cierra la sesión de todos);
- genera las claves de las notificaciones push en `claves/push-*.pem`. En un servidor ya montado las crea
  `actualizar.sh` en el siguiente despliegue. Tampoco se cambian: cada socio tendría que volver a activarlas;
- arranca Postgres, el backend y Caddy, y espera a que el backend esté sano;
- convierte el administrador de ejemplo en tu cuenta y le pone el nombre de la asociación al local;
- borra las cuentas de ejemplo `usuario@`, `tesorero@` y `demo.oauth@`.

Después entra en la app, pulsa «¿Has olvidado la contraseña?» con tu correo, ponte contraseña y completa los datos de la
asociación en Ajustes.

Comprobación: `curl -I https://aljawas-api.duckdns.org/api/news` debe responder `401`, con HTTPS válido. Solo se publica
`/api/*`: la salud, las métricas y Swagger no son accesibles desde fuera.

## 8. Copias de seguridad

`copia-seguridad.sh` hace lo siguiente:

- vuelca la base de datos y comprueba que el volcado se lee;
- empaqueta las fotos;
- guarda 14 días en `copias/`;
- si `.env` tiene `RCLONE_DESTINO`, sube cada volcado (90 días) y las fotos (nunca se borran allí).

1. Configura el remoto: `rclone config` (p. ej. Google Drive, nombre `drive`). Después pon `RCLONE_DESTINO=drive:aljawas`
   en el `.env`.
2. Prográmalo cada noche con `crontab -e`:

   ```
   30 4 * * * /home/ubuntu/aljawas-backend/deploy/copia-seguridad.sh >> /home/ubuntu/aljawas-backend/deploy/copias/registro.log 2>&1
   ```

3. Prueba la restauración de vez en cuando:

   ```
   ./restaurar.sh copias/bd-AAAAMMDD-HHMMSS.dump [copias/adjuntos-AAAAMMDD-HHMMSS.tar.gz]
   ```

   Pide escribir `RESTAURAR` antes de borrar nada.

**Sin copias fuera del servidor, perder la máquina es perderlo todo.**

## 9. Despliegue continuo (CD)

Cada release de Git Flow (merge a `master`) se despliega sola:

- **Backend** (`.github/workflows/cd.yml`): cuando el CI de `master` pasa, se hace lo siguiente:
  1. se construye la imagen arm64 en un runner ARM de GitHub;
  2. se publica como `ghcr.io/rbnicodev/aljawas-backend:<commit>` y `:latest`;
  3. el servidor la recibe por SSH: `git checkout <commit>` y `deploy/actualizar.sh <commit>`.

  `actualizar.sh` hace antes una copia de la base de datos. Si la versión nueva no arranca sana en 3 minutos, vuelve a
  la anterior (salvo migraciones de base de datos, que no se deshacen).
- **Frontend** (`reserva-app/.github/workflows/cd.yml`): en cada push a `master`, compila con `VITE_API_URL` y publica
  en el proyecto `aljawas-app` de Firebase Hosting.

Configuración en GitHub (Settings → Environments → crea `produccion` en cada repo):

| Repo | Tipo | Nombre | Valor |
|---|---|---|---|
| backend | secret | `DEPLOY_HOST` | IP o dominio de la máquina |
| backend | secret | `DEPLOY_USER` | `ubuntu` |
| backend | secret | `DEPLOY_SSH_KEY` | Clave privada **solo para despliegues** (ver abajo) |
| backend | secret | `DEPLOY_KNOWN_HOSTS` | Salida de `ssh-keyscan IP` |
| frontend | variable | `API_URL` | `https://aljawas-app-backend.duckdns.org` |
| frontend | secret | `FIREBASE_SERVICE_ACCOUNT_ALJAWAS_APP` | Lo crea `firebase init hosting:github` (sección 5) |

- **Clave de despliegue**: genérala con `ssh-keygen -t ed25519 -f despliegue -N ''` y pega el contenido de `despliegue`
  en el secret. En la máquina, la clave solo puede ejecutar un script: el CD le pasa el commit y nada más.
  - `~/desplegar.sh` (con `chmod 700`). Va fuera del repo porque el propio script lo actualiza:

    ```bash
    #!/bin/bash
    set -euo pipefail
    v="${SSH_ORIGINAL_COMMAND:-}"
    [[ "$v" =~ ^[0-9a-f]{7,40}$ ]] || { echo 'Uso: ssh ... <sha de master>' >&2; exit 2; }
    cd ~/aljawas-prod
    git fetch -q origin
    git merge-base --is-ancestor "$v" origin/master || { echo "$v no está en master" >&2; exit 3; }
    git checkout -q master
    git merge -q --ff-only origin/master
    exec deploy/actualizar.sh "$v"
    ```

  - En `~/.ssh/authorized_keys`: `command="/home/ubuntu/desplegar.sh",restrict ssh-ed25519 AAAA... github-cd`.

Mientras falten estos valores, los workflows publican lo que pueden y avisan, sin fallar.

## 10. Provisional: en un PC de casa con Tailscale Funnel

Mientras no haya máquina en Oracle, el backend puede funcionar en cualquier PC con Docker que esté siempre encendido.
**Tailscale Funnel** (gratis) le da una dirección HTTPS fija, `https://<pc>.<tailnet>.ts.net`, sin abrir puertos en el
router.

1. Instala Tailscale: `curl -fsSL https://tailscale.com/install.sh | sh` y `sudo tailscale up --operator=$USER`.
2. Si el operador da DNS en el rango `100.64.0.0/10` y el PC se queda sin internet, ejecuta
   `tailscale set --accept-dns=false --netfilter-mode=off`. Pasa con algunos operadores españoles.
3. En `deploy/.env` pon:
   - `DOMINIO_API=http://:80`;
   - `COMPOSE_FILE=docker-compose.yml:docker-compose.tailscale.yml`;
   - las URLs del frontend.
4. Ejecuta `./inicializar.sh ...`. Sin correo configurado, deja una contraseña temporal en `contrasena-inicial.txt`.
5. Publica la API con `tailscale funnel --bg 8088`. La primera vez da un enlace para activar Funnel en la cuenta.
6. En GitHub, variable `API_URL` del frontend = `https://<pc>.<tailnet>.ts.net`.

Para pasar después a Oracle: `copia-seguridad.sh` aquí, `restaurar.sh` allí, y cambiar `API_URL`.

## 11. Mantenimiento

- **Ver registros**: `docker compose logs -f backend` (desde `deploy/`).
- **Desplegar a mano una versión**: `deploy/actualizar.sh <commit>`; la última, `deploy/actualizar.sh latest`.
- **Actualizaciones de seguridad del sistema**: `sudo apt install unattended-upgrades` (Ubuntu las aplica solo).
- **Hora**: la imagen fija `TZ=Europe/Madrid`, y con ella van los avisos, las cuotas, los plazos y «hoy». Se comprueba con
  `docker compose exec backend date`. Un `TZ` en el `.env` tendría prioridad: no debe haberlo.
- **Espacio**: `docker system df`. `actualizar.sh` ya borra las imágenes viejas.
- **OAuth de Google/Apple**: si se activa, las URLs de retorno deben usar el dominio de Firebase
  (`ALJAWAS_OAUTH_REDIRECT_BASE_URL`).

## 12. Demo pública

La demo (`aljawas-a3504.web.app`, que sustituye a la app antigua) usa la **misma máquina y la misma versión** que
producción, pero aislada: los servicios `db-demo` y `backend-demo` de `docker-compose.yml` tienen su propia base de
datos y su propia red (no ven la de producción), no leen el `.env` de producción (ni correo ni OAuth), simulan el
correo y firman las sesiones con **sus propias claves JWT**, así que un token de la demo no vale en producción. Al
arrancar desactivan cualquier cuenta que no sea de una demo. Caddy publica su API en `https://<DOMINIO_API>/demo/api/`.

Cada entrada con `socio@demo` o `junta@demo` (contraseña `demo`) crea un local `DEMO-xxxx` con datos de ejemplo
(`DemoService`); cada 5 minutos se borran los de más de 60 minutos. Máximo 40 demos a la vez.

**Activarla (una vez, en el servidor):**

```bash
cd ~/aljawas-prod/deploy
mkdir -p claves-demo
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out claves-demo/private-key.pem
openssl pkey -in claves-demo/private-key.pem -pubout -out claves-demo/public-key.pem
sudo chown 10001:10001 claves-demo/*.pem && sudo chmod 400 claves-demo/private-key.pem
printf '\nCOMPOSE_PROFILES=demo\nDEMO_POSTGRES_PASSWORD=%s\n' "$(openssl rand -hex 24)" >> .env
docker compose up -d
```

Para apagarla: quitar `COMPOSE_PROFILES=demo` del `.env` y `docker compose up -d --remove-orphans`.

**Frontend:** el workflow CD de reserva-app tiene un segundo trabajo que, en cada push a master, compila con
`VITE_DEMO=true` y `VITE_API_URL=<API_URL>/demo` y publica en el proyecto de Firebase `aljawas-a3504`. Necesita el
secret `FIREBASE_SERVICE_ACCOUNT_ALJAWAS_A3504` (cuenta de servicio de ese proyecto); sin él se salta con un aviso.

## 13. Cuenta del administrador de la plataforma (god)

El god crea locales y cambia la configuración común, pero no ve datos de socios. Para activarla:

1. En el `.env` del servidor, añade `ALJAWAS_GOD_EMAIL=` con un email **distinto del de cualquier socio** (el tuyo de
   administrador del local no vale). En Gmail sirve un alias, p. ej. `nombre+god@gmail.com`.
2. Reinicia con `docker compose up -d`.
3. En la app, «¿Has olvidado la contraseña?» con ese email, y pon la contraseña desde el enlace.

Si el email es el de un socio o no es válido, el backend arranca igual y lo dice en el log (`CuentaGod`). Cambiar el
email más adelante quita el acceso a quien usara la cuenta hasta entonces.
