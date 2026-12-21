package com.aljawas.backend.payments.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;

/** Nueva cuota mensual y el mes (AAAA-MM) desde el que vale; sin mes, desde el mes que viene. */
public record CuotaRequest(
    @NotNull @PositiveOrZero BigDecimal importe,
    @Pattern(regexp = "\\d{4}-\\d{2}", message = "El mes debe ser AAAA-MM") String desde) {
}
