# Funciones compartidas por los scripts de deploy/. Se cargan con «source».

# Ejecuta un comando como root dentro de la carpeta deploy/ (montada en /d) usando Docker, sin necesitar sudo:
# quien puede usar Docker ya es root a efectos prácticos. Sirve para dar los archivos al usuario 10001 del backend.
como_root() {
  docker run --rm -v "$PWD":/d -w /d alpine:3 "$@"
}
