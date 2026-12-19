package com.aljawas.backend.users.dto;

import java.util.List;

/** Alta o edición de perfil. En la edición, los campos null no cambian. */
public record GuardarPerfilDto(String nombre, String descripcion, List<String> funciones) {
}
