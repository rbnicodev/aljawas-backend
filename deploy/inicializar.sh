#!/usr/bin/env bash
# Primer arranque en el servidor. Uso:
#   ./inicializar.sh tu@correo.es "Tu Nombre" "Nombre de la asociación"
# Crea .env (con contraseña aleatoria), las claves JWT y las carpetas; arranca todo y convierte el administrador
# de demostración en tu cuenta. Después entra en la app con «¿Has olvidado la contraseña?» para ponerte una.
set -euo pipefail
cd "$(dirname "$0")"

EMAIL=${1:?Indica tu correo}
NOMBRE=${2:?Indica tu nombre}
ASOCIACION=${3:?Indica el nombre de la asociación}

if [[ ! -f .env ]]; then
  cp .env.example .env
  sed -i "s|^POSTGRES_PASSWORD=.*|POSTGRES_PASSWORD=$(openssl rand -hex 24)|" .env
  chmod 600 .env
  echo "Creado .env. Revisa DOMINIO_API, el correo saliente y RCLONE_DESTINO antes de seguir."
  echo "Vuelve a ejecutar este script cuando esté listo."
  exit 0
fi

set -a; source .env; set +a

# Claves JWT: se generan una vez y no se tocan (cambiarlas cierra la sesión de todos)
if [[ ! -f claves/private-key.pem ]]; then
  mkdir -p claves
  openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out claves/private-key.pem 2>/dev/null
  openssl pkey -in claves/private-key.pem -pubout -out claves/public-key.pem
  sudo chown 10001:10001 claves/private-key.pem claves/public-key.pem
  sudo chmod 400 claves/private-key.pem
  echo "Claves JWT generadas en claves/."
fi

mkdir -p datos/adjuntos copias
sudo chown -R 10001:10001 datos/adjuntos

docker compose pull
docker compose up -d
./esperar-backend.sh

# El administrador de demostración pasa a ser tu cuenta; el resto de cuentas de ejemplo se borran
docker compose exec -T db sh -c 'psql -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d "$POSTGRES_DB"' <<SQL
BEGIN;
UPDATE locales SET nombre = '${ASOCIACION//\'/\'\'}' WHERE codigo = 'LOCAL_DEMO';
UPDATE usuarios SET email = lower('${EMAIL//\'/\'\'}'), nombre = '${NOMBRE//\'/\'\'}'
 WHERE email = 'admin@aljawas.local';
DELETE FROM usuarios WHERE email IN ('usuario@aljawas.local', 'tesorero@aljawas.local', 'demo.oauth@aljawas.local');
COMMIT;
SQL
echo
echo "Listo. Entra en ${ALJAWAS_FRONTEND_BASE_URL:-la app} y usa «¿Has olvidado la contraseña?» con ${EMAIL}."
