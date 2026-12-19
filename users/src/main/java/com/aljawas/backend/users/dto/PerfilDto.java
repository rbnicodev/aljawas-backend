package com.aljawas.backend.users.dto;

import java.util.List;

/**
 * Perfil del local.
 *
 * @param permisos  códigos de permiso que concede (ordenados)
 * @param funciones roles que agrupa: usuario, tesorero, noticias, cuartelero, administrador
 * @param usuarios  socios activos con este perfil
 * @param esSistema perfil por defecto del local: se puede editar pero no borrar
 */
public record PerfilDto(Integer id, String nombre, String descripcion, List<String> permisos, List<String> funciones,
                        Integer usuarios, Boolean esSistema) {
}
