package com.aljawas.backend.payments.dto;

import java.math.BigDecimal;

/** Cuenta de dinero con su saldo actual. */
public record CuentaResponse(Integer id, String nombre, String tipo, BigDecimal saldoInicial, BigDecimal saldo,
                             Boolean activa, Integer orden) {
}
