package com.aljawas.backend.payments.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Apunte del libro. efectoSocio es cómo cambia lo que debe el socio (positivo = debe más); null si el
 * movimiento no es de un socio o no cuenta (pendiente, rechazado o anulado).
 */
public record MovimientoResponse(
    Integer id,
    String tipo,
    String estado,
    LocalDate fecha,
    String concepto,
    String notas,
    BigDecimal importe,
    Integer categoriaId,
    String categoriaNombre,
    Integer cuentaId,
    String cuentaNombre,
    Integer cuentaDestinoId,
    String cuentaDestinoNombre,
    Integer usuarioId,
    String usuarioNombre,
    String origen,
    String lote,
    Integer adjuntoId,
    String registradoPorNombre,
    LocalDateTime fechaRegistro,
    String revisadoPorNombre,
    LocalDateTime fechaRevision,
    String motivoRechazo,
    Boolean anulado,
    String anuladoPorNombre,
    LocalDateTime fechaAnulacion,
    String motivoAnulacion,
    BigDecimal efectoSocio) {
}
