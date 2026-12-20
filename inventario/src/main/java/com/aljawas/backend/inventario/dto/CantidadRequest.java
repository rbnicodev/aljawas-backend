package com.aljawas.backend.inventario.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** Gastar o reponer. {@code usuarioId} solo lo puede indicar quien gestiona (para apuntarlo a otro socio). */
public record CantidadRequest(
    @NotNull @Positive @Max(1000) Integer cantidad,
    Integer usuarioId,
    @Size(max = 255) String nota) {
}
