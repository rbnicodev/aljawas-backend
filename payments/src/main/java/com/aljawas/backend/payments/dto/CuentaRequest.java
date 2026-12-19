package com.aljawas.backend.payments.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/** Alta o edición de una cuenta de dinero. tipo: CAJA, BANCO u OTRA. */
public record CuentaRequest(
    @NotBlank @Size(max = 100) String nombre,
    @NotNull String tipo,
    BigDecimal saldoInicial,
    Boolean activa,
    Integer orden) {
}
