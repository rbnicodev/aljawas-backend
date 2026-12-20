package com.aljawas.backend.users.dto;

import java.time.LocalDate;

/**
 * Datos personales que cada socio puede editar de sí mismo. Edición parcial: null mantiene, texto vacío borra.
 * El email, el nº de socio, el perfil y la fecha de alta solo los cambia la junta.
 */
public record MisDatosDto(String nombre, String telefono, String dni, String direccion, String codigoPostal,
                          String localidad, String provincia, LocalDate fechaNacimiento) {
}
