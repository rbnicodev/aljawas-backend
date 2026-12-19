package com.aljawas.backend.users.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Socio. Los datos personales (DNI, domicilio, teléfono, nacimiento) solo llegan a quien gestiona usuarios y al
 * propio socio, que son los únicos que pueden ver un usuario.
 *
 * @param bloqueado      bloqueo manual del administrador
 * @param bloqueadoHasta fin del bloqueo temporal por intentos fallidos; null si no está bloqueado
 * @param accesoPendiente aún no ha puesto contraseña ni vinculado Google/Apple: no ha entrado nunca
 */
public record UsuarioResponseDto(
    Integer id,
    String nombre,
    String email,
    String fotoUrl,
    Integer localId,
    Boolean esGod,
    Boolean activo,
    LocalDateTime fechaCreacion,
    Integer perfilId,
    String perfilNombre,
    Boolean bloqueado,
    LocalDateTime bloqueadoHasta,
    Integer numeroSocio,
    String telefono,
    String dni,
    String direccion,
    String codigoPostal,
    String localidad,
    String provincia,
    LocalDate fechaNacimiento,
    LocalDate fechaAlta,
    LocalDate fechaBaja,
    LocalDateTime ultimoAcceso,
    Boolean accesoPendiente) {
}
