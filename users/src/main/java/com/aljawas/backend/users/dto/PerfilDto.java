package com.aljawas.backend.users.dto;

import java.util.List;

/** Perfil del local con los códigos de permiso que concede (ordenados). */
public record PerfilDto(Integer id, String nombre, String descripcion, List<String> permisos) {
}
