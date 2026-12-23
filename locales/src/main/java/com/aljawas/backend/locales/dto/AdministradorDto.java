package com.aljawas.backend.locales.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Persona a la que el god encarga la administración de un local. Recibe un email para poner su contraseña. */
public record AdministradorDto(
    @NotBlank(message = "nombre es obligatorio") @Size(max = 255) String nombre,
    @NotBlank(message = "email es obligatorio") @Size(max = 255)
    @Pattern(regexp = "\\s*[^@\\s]+@[^@\\s]+\\.[^@\\s]+\\s*", message = "email no es válido") String email) {
}
