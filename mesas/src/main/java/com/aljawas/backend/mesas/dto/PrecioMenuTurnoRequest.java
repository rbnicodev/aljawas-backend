package com.aljawas.backend.mesas.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;

public record PrecioMenuTurnoRequest(
        @NotNull @PositiveOrZero BigDecimal precioMenuAdulto,
        @NotNull @PositiveOrZero BigDecimal precioMenuNino) {
}
