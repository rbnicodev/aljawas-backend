package com.aljawas.backend.locales.dto;

import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/** Datos del local como asociación, editables por su administrador. Un texto vacío borra el dato. */
public record DatosAsociacionDto(
    @Size(max = 255) String nombre,
    String descripcion,
    @Size(max = 255) String direccion,
    @Size(max = 10) String codigoPostal,
    @Size(max = 100) String ciudad,
    @Size(max = 100) String provincia,
    @Size(max = 20) String telefono,
    @Size(max = 255) String email,
    @Size(max = 255) String website,
    @Size(max = 20) String nif,
    @Size(max = 50) String numeroRegistro,
    LocalDate fechaConstitucion) {
}
