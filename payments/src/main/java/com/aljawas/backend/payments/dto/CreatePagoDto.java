package com.aljawas.backend.payments.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;

/** Cobro. Si se indica facturaId, el monto no puede superar lo pendiente de esa factura. */
public record CreatePagoDto(
    @NotNull Integer usuarioId,
    @NotNull Integer localId,
    @NotNull @Positive BigDecimal monto,
    Integer facturaId,
    String descripcion,
    String metodoPago,
    String referencia
) {}
