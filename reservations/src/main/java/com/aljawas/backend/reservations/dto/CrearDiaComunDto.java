package com.aljawas.backend.reservations.dto;

import java.time.LocalDate;

/** Petición para marcar un día común. localId opcional: por defecto, el del token. */
public record CrearDiaComunDto(LocalDate fecha, String titulo, Integer localId) {
}
