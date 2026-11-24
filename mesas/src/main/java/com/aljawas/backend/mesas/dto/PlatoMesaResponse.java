package com.aljawas.backend.mesas.dto;

import com.aljawas.backend.mesas.model.PlatoMesa;

public record PlatoMesaResponse(
        Integer id,
        Integer menuId,
        String tipo,
        String nombre,
        String descripcion,
        Boolean disponible) {

    public static PlatoMesaResponse from(PlatoMesa p) {
        return new PlatoMesaResponse(p.getId(), p.getMenuId(), p.getTipo(), p.getNombre(),
                p.getDescripcion(), p.getDisponible());
    }
}
