package com.aljawas.backend.mesas.dto;

import com.aljawas.backend.mesas.model.MenuMesa;
import com.aljawas.backend.mesas.model.PlatoMesa;

import java.math.BigDecimal;
import java.util.List;

public record MenuMesaResponse(
        Integer id,
        Integer turnoId,
        BigDecimal precioAdulto,
        BigDecimal precioNino,
        List<PlatoMesaResponse> platos) {

    public static MenuMesaResponse from(MenuMesa m, List<PlatoMesa> platos) {
        return new MenuMesaResponse(m.getId(), m.getTurnoId(), m.getPrecioAdulto(), m.getPrecioNino(),
                platos.stream().map(PlatoMesaResponse::from).toList());
    }
}
