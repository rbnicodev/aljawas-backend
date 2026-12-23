#!/usr/bin/env bash
# Crea, si faltan, las claves con las que el backend envía notificaciones push (VAPID). Lo llaman inicializar.sh y
# actualizar.sh. No se cambian nunca más: con otras, cada socio tendría que volver a activarlas.
set -euo pipefail
cd "$(dirname "$0")"
source ./comun.sh

[[ -f claves/push-private.pem && -f claves/push-public.pem ]] && exit 0

# claves/ puede ser de otro usuario y ni dejarse leer: se generan aparte y las coloca root, que nunca pisa las que haya
mkdir -p claves
umask 077
tmp=$(mktemp -d ./claves-push.XXXXXX)
trap 'rm -rf "$tmp"' EXIT
openssl genpkey -algorithm EC -pkeyopt ec_paramgen_curve:P-256 -out "$tmp/privada" 2>/dev/null
openssl pkey -in "$tmp/privada" -pubout -out "$tmp/publica"
como_root sh -c '
  set -e
  if [ -f claves/push-private.pem ] && [ -f claves/push-public.pem ]; then exit 0; fi
  cp "$1/publica" claves/push-public.pem
  cp "$1/privada" claves/push-private.pem
  chown 10001:10001 claves/push-public.pem claves/push-private.pem
  chmod 444 claves/push-public.pem
  chmod 400 claves/push-private.pem
  echo "Claves de notificaciones push generadas en claves/."' sh "$tmp"
