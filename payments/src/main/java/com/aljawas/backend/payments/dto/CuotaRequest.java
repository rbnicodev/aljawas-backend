package com.aljawas.backend.payments.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;

/** Cuota mensual del local; 0 = no se generan cuotas. */
public record CuotaRequest(@NotNull @PositiveOrZero BigDecimal importe) {
}
