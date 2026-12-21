package com.aljawas.backend.users.dto;

import java.util.List;

/**
 * Rol del local: un paquete de permisos que se combina en perfiles.
 *
 * @param nombre       identificador del rol dentro del local (en los perfiles, «funciones»)
 * @param titulo       cómo se muestra (en los roles por defecto, p. ej. «Socio» para «usuario»)
 * @param capacidades  claves del catálogo que el rol tiene completas
 * @param permisos     códigos de permiso del rol (ordenados)
 * @param perfiles     perfiles del local que lo incluyen
 * @param porDefecto   rol de serie (usuario, tesorero, noticias, cuartelero, administrador): no se renombra ni se borra
 */
public record RolDto(Integer id, String nombre, String titulo, String descripcion, List<String> capacidades,
                     List<String> permisos, Integer perfiles, Boolean porDefecto) {
}
