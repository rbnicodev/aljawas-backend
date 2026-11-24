package com.aljawas.backend.mesas.dto;

import com.aljawas.backend.mesas.model.PlantillaTurnoMesa;

import java.time.LocalTime;

public record PlantillaTurnoResponse(
        Integer id,
        String nombre,
        Integer orden,
        Integer diasDesdeInicio,
        LocalTime horaInicio,
        Boolean activo) {

    public static PlantillaTurnoResponse from(PlantillaTurnoMesa p) {
        return new PlantillaTurnoResponse(p.getId(), p.getNombre(), p.getOrden(),
                p.getDiasDesdeInicio(), p.getHoraInicio(), p.getActivo());
    }
}
