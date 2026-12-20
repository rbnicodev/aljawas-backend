package com.aljawas.backend.payments.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/**
 * Alta o edición de un gasto fijo mensual. Lo paga un socio ({@code usuarioId}) o el local desde una cuenta
 * ({@code cuentaId}): uno de los dos. {@code dia}: 1–31 (en meses más cortos, el último día).
 * {@code pagoAutomatico} (solo si lo paga el local): domiciliado, se apunta el gasto directamente; si no, cada mes
 * queda un pago pendiente hasta que se paga de verdad.
 * {@code esteMes} (solo al crear): si ya se apunta el de este mes cuando llegue su día; si no, empieza el mes que viene.
 */
public record GastoFijoRequest(
    @NotBlank @Size(max = 200) String concepto,
    @NotNull @DecimalMin(value = "0.01") @Digits(integer = 10, fraction = 2) BigDecimal importe,
    @NotNull Integer categoriaId,
    Integer usuarioId,
    Integer cuentaId,
    @NotNull @Min(1) @Max(31) Integer dia,
    Boolean activo,
    Boolean pagoAutomatico,
    Boolean esteMes) {
}
