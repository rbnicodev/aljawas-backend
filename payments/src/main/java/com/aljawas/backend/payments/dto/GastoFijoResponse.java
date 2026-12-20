package com.aljawas.backend.payments.dto;

import java.math.BigDecimal;

/** Gasto fijo mensual. {@code ultimoMes}: último mes apuntado (AAAA-MM) o null si aún ninguno. */
public record GastoFijoResponse(
    Integer id,
    String concepto,
    BigDecimal importe,
    Integer categoriaId,
    String categoriaNombre,
    Integer usuarioId,
    String usuarioNombre,
    Integer cuentaId,
    String cuentaNombre,
    Integer dia,
    String desde,
    Boolean activo,
    Boolean pagoAutomatico,
    String ultimoMes) {
}
