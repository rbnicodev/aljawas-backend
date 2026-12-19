package com.aljawas.backend.reservations.dto;

import com.aljawas.backend.reservations.model.DiaComun;

import java.time.LocalDate;

/** Día común del local. */
public record DiaComunDto(Integer id, Integer localId, LocalDate fecha, String titulo) {

    public static DiaComunDto de(DiaComun d) {
        return new DiaComunDto(d.id, d.localId, d.fecha, d.titulo);
    }
}
