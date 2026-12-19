package com.aljawas.backend.payments.dto;

import java.math.BigDecimal;

/** Cuenta del socio que pregunta. saldo positivo = lo que debe; negativo = lo que se le debe. */
public record MiCuentaResponse(BigDecimal saldo, BigDecimal cuotaMensual, Boolean exentoCuota, long gastosPendientes) {
}
