package com.aljawas.backend.inventario.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/**
 * Alta o cambio de un producto. Sin precio solo se controlan las existencias. {@code stockInicial} solo se usa al
 * crearlo; después, las existencias cambian con compras, consumos, reposiciones y recuentos.
 */
public record ProductoRequest(
    @NotBlank @Size(max = 100) String nombre,
    @Size(max = 30) String unidad,
    @Size(max = 50) String grupo,
    @Positive BigDecimal precio,
    @PositiveOrZero @Max(100000) Integer stockMinimo,
    Boolean activo,
    @PositiveOrZero @Max(100000) Integer stockInicial) {
}
