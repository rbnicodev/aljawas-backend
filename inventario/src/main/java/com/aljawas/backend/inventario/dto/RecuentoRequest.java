package com.aljawas.backend.inventario.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/** Lo que hay de verdad al contarlo; las existencias pasan a ser esto. */
public record RecuentoRequest(
    @NotNull @PositiveOrZero @Max(100000) Integer stock,
    @Size(max = 255) String nota) {
}
