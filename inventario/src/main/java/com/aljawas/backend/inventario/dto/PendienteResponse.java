package com.aljawas.backend.inventario.dto;

import java.math.BigDecimal;

/** Lo que un socio tiene sin reponer de un producto, sumando sus consumos. */
public record PendienteResponse(
    Integer usuarioId,
    String usuarioNombre,
    Integer productoId,
    String productoNombre,
    String unidad,
    Integer unidades,
    BigDecimal importe) {
}
