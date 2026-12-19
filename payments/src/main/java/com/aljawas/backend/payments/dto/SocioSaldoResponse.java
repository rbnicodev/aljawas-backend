package com.aljawas.backend.payments.dto;

import java.math.BigDecimal;

/** saldo positivo = lo que debe el socio; negativo = lo que se le debe. */
public record SocioSaldoResponse(Integer usuarioId, String nombre, BigDecimal saldo, Boolean exentoCuota,
                                 Boolean activo, long gastosPendientes) {
}
