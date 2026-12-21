package com.aljawas.backend.users.dto;

import java.util.List;

/** Alta o edición de rol. En la edición, los campos null no cambian. El nombre de un rol por defecto no se cambia. */
public record GuardarRolDto(String nombre, String descripcion, List<String> capacidades) {
}
