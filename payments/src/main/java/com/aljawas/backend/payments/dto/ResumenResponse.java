package com.aljawas.backend.payments.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * Estado de la tesorería. Las cuentas y lo que deben los socios es a día de hoy; ingresos, gastos y el
 * desglose por categoría son del año pedido.
 */
public record ResumenResponse(
    int anio,
    List<CuentaResponse> cuentas,
    BigDecimal totalCuentas,
    BigDecimal debenSocios,
    BigDecimal seDebeASocios,
    long gastosPendientes,
    BigDecimal ingresos,
    BigDecimal gastos,
    BigDecimal resultado,
    List<LineaCategoria> porCategoria,
    BigDecimal cuotaMensual) {

    public record LineaCategoria(Integer categoriaId, String nombre, String tipo, BigDecimal importe) {
    }
}
