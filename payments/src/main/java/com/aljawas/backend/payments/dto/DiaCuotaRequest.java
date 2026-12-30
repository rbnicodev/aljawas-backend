package com.aljawas.backend.payments.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

/** Día del mes anterior en que se carga la cuota; 0 = el día 1 de su mes. */
public record DiaCuotaRequest(@NotNull @PositiveOrZero @Max(31) Integer dia) {
}
