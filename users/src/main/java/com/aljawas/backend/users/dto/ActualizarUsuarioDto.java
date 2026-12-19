package com.aljawas.backend.users.dto;

import java.time.LocalDate;

/**
 * Edición parcial: los campos null se mantienen; un texto vacío borra el dato. El local no se puede cambiar.
 * bloqueado = true bloquea el acceso sin caducidad; false levanta también el bloqueo temporal por intentos fallidos.
 * activo = false da de baja (fecha de baja hoy); true lo readmite.
 */
public record ActualizarUsuarioDto(String nombre, String email, String fotoUrl, Integer perfilId, Boolean activo,
                                   Boolean bloqueado, Integer numeroSocio, String telefono, String dni, String direccion,
                                   String codigoPostal, String localidad, String provincia, LocalDate fechaNacimiento,
                                   LocalDate fechaAlta) {

    public ActualizarUsuarioDto(String nombre, String email, String fotoUrl, Integer perfilId, Boolean activo,
                                Boolean bloqueado) {
        this(nombre, email, fotoUrl, perfilId, activo, bloqueado, null, null, null, null, null, null, null, null, null);
    }
}
