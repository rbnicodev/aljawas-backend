package com.aljawas.backend.inventario.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

/** Compra del local: suma existencias y, si se indica importe, apunta el gasto en tesorería (cuenta y categoría). */
public record CompraRequest(
    @NotNull @Positive @Max(100000) Integer cantidad,
    LocalDate fecha,
    @Positive BigDecimal importe,
    Integer cuentaId,
    Integer categoriaId,
    @Size(max = 255) String nota) {
}
