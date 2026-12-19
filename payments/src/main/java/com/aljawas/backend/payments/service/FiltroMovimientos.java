package com.aljawas.backend.payments.service;

import java.time.LocalDate;

/** Filtros del libro de movimientos. Los null no filtran. */
public record FiltroMovimientos(LocalDate desde, LocalDate hasta, String tipo, Integer cuentaId, Integer categoriaId,
                                Integer usuarioId, String estado, boolean incluirAnulados) {

    public static FiltroMovimientos deSocio(Integer usuarioId) {
        return new FiltroMovimientos(null, null, null, null, null, usuarioId, null, false);
    }
}
