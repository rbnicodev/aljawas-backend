package com.aljawas.backend.mesas.dto;

import jakarta.validation.constraints.NotBlank;

public record PlatoMesaRequest(
        @NotBlank String tipo,
        @NotBlank String nombre,
        String descripcion) {
}
