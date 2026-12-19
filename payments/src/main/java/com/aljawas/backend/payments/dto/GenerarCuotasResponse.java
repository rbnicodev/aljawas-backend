package com.aljawas.backend.payments.dto;

/** Cuotas creadas; los socios que ya la tenían (aunque anulada) no cuentan. */
public record GenerarCuotasResponse(String periodo, int creadas) {
}
