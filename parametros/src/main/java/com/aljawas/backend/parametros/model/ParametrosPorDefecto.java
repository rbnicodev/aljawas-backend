package com.aljawas.backend.parametros.model;

import java.util.Map;

/**
 * Valores iniciales de los parámetros configurables por local.
 * Cada clave debe tener su tooltip en {@code parametros.properties} y viceversa.
 */
public final class ParametrosPorDefecto {

    public static final Map<String, ValorPorDefecto> VALORES = Map.of(
        "mesas.aforo_adultos_por_turno", new ValorPorDefecto("40", TipoParametro.INTEGER),
        "mesas.aforo_ninos_por_turno", new ValorPorDefecto("0", TipoParametro.INTEGER),
        "mesas.horas_limite_edicion", new ValorPorDefecto("24", TipoParametro.INTEGER),
        "mesas.horas_limite_borrado", new ValorPorDefecto("24", TipoParametro.INTEGER),
        "usuarios.horas_validez_enlace_contrasena", new ValorPorDefecto("168", TipoParametro.INTEGER),
        "tesoreria.cuota_mensual", new ValorPorDefecto("0", TipoParametro.DECIMAL),
        "tesoreria.cuota_desde", new ValorPorDefecto("", TipoParametro.STRING),
        "tesoreria.cuota_anterior", new ValorPorDefecto("0", TipoParametro.DECIMAL),
        "reservas.dias_recordatorio_limpieza", new ValorPorDefecto("1", TipoParametro.INTEGER),
        "tesoreria.dia_aviso_deudas", new ValorPorDefecto("5", TipoParametro.INTEGER)
    );

    private ParametrosPorDefecto() {
    }
}
