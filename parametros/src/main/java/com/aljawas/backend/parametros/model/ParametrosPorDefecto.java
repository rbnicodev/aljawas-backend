package com.aljawas.backend.parametros.model;

import java.util.Map;

/**
 * Valores iniciales de los parámetros configurables por local.
 * Cada clave debe tener su tooltip en {@code parametros.properties} y viceversa.
 */
public final class ParametrosPorDefecto {

    public static final Map<String, ValorPorDefecto> VALORES = Map.of();

    private ParametrosPorDefecto() {
    }
}
