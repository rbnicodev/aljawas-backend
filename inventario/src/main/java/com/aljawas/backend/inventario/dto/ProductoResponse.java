package com.aljawas.backend.inventario.dto;

import java.math.BigDecimal;

/** Producto con sus existencias y, para quien lo consulta, lo que tiene sin reponer y cuánto le cuesta. */
public record ProductoResponse(
    Integer id,
    String nombre,
    String unidad,
    String grupo,
    BigDecimal precio,
    Integer stock,
    Integer stockMinimo,
    Boolean activo,
    Boolean bajoMinimo,
    Integer miPendiente,
    BigDecimal miDeuda) {
}
