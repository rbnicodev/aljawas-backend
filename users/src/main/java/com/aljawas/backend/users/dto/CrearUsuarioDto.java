package com.aljawas.backend.users.dto;

/**
 * localId solo lo usa el god; un administrador de local crea usuarios en su propio local.
 * La contraseña inicial es obligatoria y el usuario deberá cambiarla en su primer acceso.
 */
public record CrearUsuarioDto(String nombre, String email, String fotoUrl, Integer localId, Integer perfilId,
                              String password) {
}
