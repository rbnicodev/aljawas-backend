package com.aljawas.backend.payments.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Categoría propia del local. tipo: INGRESO o GASTO. */
public record CategoriaRequest(@NotBlank @Size(max = 100) String nombre, @NotNull String tipo, Boolean activa) {
}
