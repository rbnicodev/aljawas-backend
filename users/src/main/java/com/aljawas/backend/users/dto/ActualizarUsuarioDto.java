package com.aljawas.backend.users.dto;

/**
 * Campos null se mantienen sin cambios. El local de un usuario no se puede cambiar desde aquí.
 */
public record ActualizarUsuarioDto(String nombre, String email, String fotoUrl, Integer perfilId, Boolean activo) {
}
