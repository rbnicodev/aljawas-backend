package com.aljawas.backend.payments.dto;

import jakarta.validation.constraints.NotNull;

/**
 * Aprueba un gasto adelantado por un socio. Con cuentaId se le devuelve el dinero en el acto desde esa cuenta;
 * si no, queda a su favor en su cuenta (se descuenta de lo que deba).
 */
public record AprobarGastoRequest(@NotNull Integer categoriaId, Integer cuentaId) {
}
