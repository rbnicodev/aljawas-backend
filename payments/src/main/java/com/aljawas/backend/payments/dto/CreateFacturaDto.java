package com.aljawas.backend.payments.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;

/** Usuario nulo = factura común del local. */
public record CreateFacturaDto(
    @NotNull Integer localId,
    Integer usuarioId,
    @NotBlank String concepto,
    String descripcion,
    @NotNull @Positive BigDecimal importe
) {}
