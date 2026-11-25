package com.aljawas.backend.mesas.dto;

import jakarta.validation.constraints.PositiveOrZero;

public record LimiteEdicionTurnoRequest(
        @PositiveOrZero Integer horasLimiteEdicion) {
}
