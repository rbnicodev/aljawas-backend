package com.aljawas.backend.payments.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Apunte manual del tesorero. Qué campos lleva depende del tipo:
 * INGRESO/GASTO cuenta y categoría; TRASPASO cuenta y cuentaDestino; CARGO/ABONO socio y categoría;
 * COBRO/PAGO_SOCIO socio y cuenta; GASTO_SOCIO socio y categoría.
 */
public record MovimientoRequest(
    @NotNull String tipo,
    @NotNull LocalDate fecha,
    @NotBlank @Size(max = 255) String concepto,
    String notas,
    @NotNull @Positive BigDecimal importe,
    Integer categoriaId,
    Integer cuentaId,
    Integer cuentaDestinoId,
    Integer usuarioId,
    Integer adjuntoId) {
}
