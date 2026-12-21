package com.aljawas.backend.payments.dto;

import java.math.BigDecimal;

/**
 * Cuota mensual del local.
 *
 * @param importe        la que vale este mes (0 = sin cuota)
 * @param proximoImporte la que valdrá desde {@code desde}, si hay un cambio programado; si no, null
 * @param desde          mes (AAAA-MM) del cambio programado; si no hay, null
 * @param mes            mes en curso (AAAA-MM)
 * @param cargadas       socios con la cuota del mes en curso ya cargada
 */
public record CuotaResponse(BigDecimal importe, BigDecimal proximoImporte, String desde, String mes, long cargadas) {
}
