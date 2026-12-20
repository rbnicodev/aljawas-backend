package com.aljawas.backend.payments.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;
import java.time.LocalDate;

/** Pagar un pago pendiente: de qué cuenta sale, cuándo y cuánto (sin importe, el previsto). */
public record PagarPendienteRequest(
    @NotNull LocalDate fecha,
    @NotNull Integer cuentaId,
    @Positive @Digits(integer = 10, fraction = 2) BigDecimal importe) {
}
