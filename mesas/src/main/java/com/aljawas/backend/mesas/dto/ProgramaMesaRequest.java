package com.aljawas.backend.mesas.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public record ProgramaMesaRequest(
        @NotBlank String nombre,
        @NotNull LocalDate fechaInicio) {
}
