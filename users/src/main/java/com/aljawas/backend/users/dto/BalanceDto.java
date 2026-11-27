package com.aljawas.backend.users.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * balance es la deuda pendiente: suma de importes de las facturas del usuario menos lo ya cobrado.
 */
public record BalanceDto(Integer userId, BigDecimal balance, String currency, LocalDateTime lastUpdated) {
}
