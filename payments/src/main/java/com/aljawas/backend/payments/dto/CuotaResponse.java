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
 * @param diaCarga       día del mes anterior en que se carga la cuota (0 = el día 1 de su mes; 31 = el último día)
 * @param adelantadas    socios con la cuota del mes que viene ya cargada
 */
public record CuotaResponse(BigDecimal importe, BigDecimal proximoImporte, String desde, String mes, long cargadas,
                            int diaCarga, long adelantadas) {
}
