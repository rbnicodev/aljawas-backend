package com.aljawas.backend.payments.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

/** Un socio comunica un gasto que ha pagado de su bolsillo. Queda pendiente de que lo apruebe el tesorero. */
public record GastoSocioRequest(
    @NotNull LocalDate fecha,
    @NotBlank @Size(max = 255) String concepto,
    String notas,
    @NotNull @Positive BigDecimal importe,
    Integer categoriaId,
    Integer adjuntoId) {
}
