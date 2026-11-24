package com.aljawas.backend.mesas.dto;

/**
 * Un comensal adulto de la reserva. El plato principal es obligatorio; entrante y postre son opcionales.
 */
public record ComensalMesaRequest(Integer entranteId, Integer principalId, Integer postreId) {}
