package com.aljawas.backend.users.dto;

import java.time.LocalDate;

/**
 * Alta de socio. localId solo lo usa el god; un administrador de local crea socios en su propio local.
 * No se envía contraseña: el socio recibe un enlace por email para establecerla. Sin numeroSocio se le da el
 * siguiente libre; sin fechaAlta, hoy.
 */
public record CrearUsuarioDto(String nombre, String email, String fotoUrl, Integer localId, Integer perfilId,
                              Integer numeroSocio, String telefono, String dni, String direccion, String codigoPostal,
                              String localidad, String provincia, LocalDate fechaNacimiento, LocalDate fechaAlta) {

    public CrearUsuarioDto(String nombre, String email, String fotoUrl, Integer localId, Integer perfilId) {
        this(nombre, email, fotoUrl, localId, perfilId, null, null, null, null, null, null, null, null, null);
    }
}
