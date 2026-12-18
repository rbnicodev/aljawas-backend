package com.aljawas.backend.users.dto;

/**
 * localId solo lo usa el god; un administrador de local crea usuarios en su propio local.
 * No se envía contraseña: el usuario recibe un enlace por email para establecerla.
 */
public record CrearUsuarioDto(String nombre, String email, String fotoUrl, Integer localId, Integer perfilId) {
}
