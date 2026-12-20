package com.aljawas.backend.payments.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Lo que el local debe pagar (p. ej. el alquiler del mes): aún no ha salido dinero de ninguna cuenta. */
public record PagoPendienteResponse(
    Integer id,
    Integer gastoFijoId,
    String periodo,
    LocalDate fecha,
    String concepto,
    BigDecimal importe,
    Integer categoriaId,
    String categoriaNombre,
    Integer cuentaId,
    String cuentaNombre) {
}
