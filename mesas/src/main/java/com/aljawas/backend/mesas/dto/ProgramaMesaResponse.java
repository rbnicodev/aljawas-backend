package com.aljawas.backend.mesas.dto;

import com.aljawas.backend.mesas.model.ProgramaMesa;

import java.time.LocalDate;

public record ProgramaMesaResponse(
        Integer id,
        Integer localId,
        String nombre,
        LocalDate fechaInicio) {

    public static ProgramaMesaResponse from(ProgramaMesa p) {
        return new ProgramaMesaResponse(p.getId(), p.getLocalId(), p.getNombre(), p.getFechaInicio());
    }
}
