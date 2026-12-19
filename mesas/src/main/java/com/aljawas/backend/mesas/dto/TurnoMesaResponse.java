package com.aljawas.backend.mesas.dto;

import com.aljawas.backend.mesas.model.TurnoMesa;

import java.time.LocalDate;
import java.time.LocalTime;

public record TurnoMesaResponse(
        Integer id,
        Integer localId,
        Integer programaId,
        String nombre,
        Integer orden,
        LocalDate fecha,
        LocalTime horaInicio,
        Integer horasLimiteEdicion) {
    public static TurnoMesaResponse from(TurnoMesa t) {
        return new TurnoMesaResponse(t.getId(), t.getLocalId(), t.getProgramaId(), t.getNombre(),
                t.getOrden(), t.getFecha(), t.getHoraInicio(), t.getHorasLimiteEdicion());
    }
}
