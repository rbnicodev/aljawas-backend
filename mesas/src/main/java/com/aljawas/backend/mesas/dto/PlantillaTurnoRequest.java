package com.aljawas.backend.mesas.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalTime;

public record PlantillaTurnoRequest(
        @NotBlank String nombre,
        @NotNull @Min(1) Integer orden,
        @NotNull @Min(0) Integer diasDesdeInicio,
        @NotNull LocalTime horaInicio) {
}
