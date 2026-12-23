#!/usr/bin/env bash
# Crea, si faltan, las claves con las que el backend envía notificaciones push (VAPID). Lo llaman inicializar.sh y
# actualizar.sh. No se cambian nunca más: con otras, cada socio tendría que volver a activarlas.
set -euo pipefail
cd "$(dirname "$0")"
source ./comun.sh

[[ -f claves/push-private.pem && -f claves/push-public.pem ]] && exit 0

mkdir -p claves
rm -f claves/push-*.tmp
(umask 077; openssl genpkey -algorithm EC -pkeyopt ec_paramgen_curve:P-256 -out claves/push-private.tmp)
openssl pkey -in claves/push-private.tmp -pubout -out claves/push-public.tmp
como_root sh -c 'chown 10001:10001 claves/push-*.tmp && chmod 400 claves/push-private.tmp && chmod 444 claves/push-public.tmp \
  && mv claves/push-public.tmp claves/push-public.pem && mv claves/push-private.tmp claves/push-private.pem'
echo "Claves de notificaciones push generadas en claves/."
