package com.aljawas.backend.mesas.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.time.LocalTime;

/** Turno suelto de un programa (añadido a mano o editado): nombre, día y hora. */
public record TurnoMesaRequest(
        @NotBlank String nombre,
        @NotNull LocalDate fecha,
        @NotNull LocalTime horaInicio) {
}
