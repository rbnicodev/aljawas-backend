package com.aljawas.backend.parametros.model;

import java.util.Map;

/**
 * Valores iniciales de los parámetros configurables por local.
 * Cada clave debe tener su tooltip en {@code parametros.properties} y viceversa.
 */
public final class ParametrosPorDefecto {

    public static final Map<String, ValorPorDefecto> VALORES = Map.ofEntries(
        Map.entry("mesas.aforo_adultos_por_turno", new ValorPorDefecto("40", TipoParametro.INTEGER)),
        Map.entry("mesas.aforo_ninos_por_turno", new ValorPorDefecto("0", TipoParametro.INTEGER)),
        Map.entry("mesas.horas_limite_edicion", new ValorPorDefecto("24", TipoParametro.INTEGER)),
        Map.entry("mesas.horas_limite_borrado", new ValorPorDefecto("24", TipoParametro.INTEGER)),
        Map.entry("usuarios.horas_validez_enlace_contrasena", new ValorPorDefecto("168", TipoParametro.INTEGER)),
        Map.entry("tesoreria.cuota_mensual", new ValorPorDefecto("0", TipoParametro.DECIMAL)),
        Map.entry("tesoreria.cuota_desde", new ValorPorDefecto("", TipoParametro.STRING)),
        Map.entry("tesoreria.cuota_anterior", new ValorPorDefecto("0", TipoParametro.DECIMAL)),
        Map.entry("reservas.dias_recordatorio_limpieza", new ValorPorDefecto("1", TipoParametro.INTEGER)),
        Map.entry("tesoreria.dia_aviso_deudas", new ValorPorDefecto("5", TipoParametro.INTEGER)),
        Map.entry("tesoreria.dia_carga_cuota", new ValorPorDefecto("28", TipoParametro.INTEGER))
    );

    private ParametrosPorDefecto() {
    }
}
