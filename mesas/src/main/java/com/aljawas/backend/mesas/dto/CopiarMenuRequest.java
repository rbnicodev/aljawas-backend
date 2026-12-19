package com.aljawas.backend.mesas.dto;

import jakarta.validation.constraints.NotNull;

/** Turno del que se copian precios y platos. */
public record CopiarMenuRequest(@NotNull Integer turnoOrigenId) {
}
