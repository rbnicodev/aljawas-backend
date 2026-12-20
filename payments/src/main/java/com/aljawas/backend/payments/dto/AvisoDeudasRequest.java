package com.aljawas.backend.payments.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

/** Día del mes en que se avisa por email a los socios con deuda; 0 = no se envía. */
public record AvisoDeudasRequest(@NotNull @PositiveOrZero @Max(31) Integer dia) {
}
