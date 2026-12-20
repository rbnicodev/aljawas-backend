package com.aljawas.backend.inventario.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Entrada del historial. En un CONSUMO, {@code pendiente} son las unidades sin reponer e {@code importePendiente} lo
 * que se le carga; en una REPOSICION, {@code cubiertas} son las unidades que anularon deuda (el resto fue de más).
 */
public record MovimientoInventarioResponse(
    Integer id,
    Integer productoId,
    String productoNombre,
    String unidad,
    String tipo,
    Integer cantidad,
    Integer variacion,
    Integer stockResultante,
    Integer usuarioId,
    String usuarioNombre,
    String registradoPorNombre,
    LocalDateTime fecha,
    BigDecimal precioUnitario,
    Integer pendiente,
    BigDecimal importePendiente,
    Integer cubiertas,
    String nota,
    Boolean anulado,
    Integer movimientoTesoreriaId,
    Boolean deshacible) {
}
