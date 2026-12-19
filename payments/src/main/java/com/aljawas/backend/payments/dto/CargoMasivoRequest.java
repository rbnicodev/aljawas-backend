package com.aljawas.backend.payments.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Pago puntual que se carga a varios socios a la vez. Sin usuarioIds, a todos los socios activos.
 * Sin categoría, «Aportaciones extraordinarias».
 */
public record CargoMasivoRequest(
    @NotNull LocalDate fecha,
    @NotBlank @Size(max = 255) String concepto,
    String notas,
    @NotNull @Positive BigDecimal importe,
    Integer categoriaId,
    List<Integer> usuarioIds) {
}
