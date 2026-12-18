package com.aljawas.backend.users.dto;

/**
 * Campos null se mantienen sin cambios. El local de un usuario no se puede cambiar desde aquí.
 * bloqueado = true bloquea el acceso sin caducidad; false levanta también el bloqueo temporal por intentos fallidos.
 */
public record ActualizarUsuarioDto(String nombre, String email, String fotoUrl, Integer perfilId, Boolean activo,
                                   Boolean bloqueado) {
}
