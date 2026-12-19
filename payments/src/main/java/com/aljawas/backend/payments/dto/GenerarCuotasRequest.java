package com.aljawas.backend.payments.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/** Mes a generar, AAAA-MM. No puede ser posterior al mes en curso. */
public record GenerarCuotasRequest(@NotNull @Pattern(regexp = "\\d{4}-(0[1-9]|1[0-2])") String periodo) {
}
