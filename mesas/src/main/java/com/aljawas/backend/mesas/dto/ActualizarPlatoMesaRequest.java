package com.aljawas.backend.mesas.dto;

import jakarta.validation.constraints.NotBlank;

/** Datos completos del plato; disponible null = sin cambios. */
public record ActualizarPlatoMesaRequest(
        @NotBlank String tipo,
        @NotBlank String nombre,
        String descripcion,
        Boolean disponible) {
}
