package com.aljawas.backend.payments.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Contabilidad de un periodo tal como se entrega a la gestoría: resultado por categorías (devengo: los gastos fijos
 * del local cuentan en el mes que tocaban, aunque se paguen después o aún no se hayan pagado), cómo ha cambiado el
 * dinero de cada cuenta, el libro diario y la situación al cierre: lo que deben o se debe a los socios y los pagos
 * pendientes (acreedores).
 */
public record InformeContable(
    Asociacion asociacion,
    LocalDate desde,
    LocalDate hasta,
    LocalDateTime generado,
    String generadoPor,
    BigDecimal ingresos,
    BigDecimal gastos,
    BigDecimal resultado,
    List<LineaCategoria> categorias,
    List<LineaCuenta> cuentas,
    List<Apunte> apuntes,
    List<LineaSocio> socios,
    List<LineaAcreedor> acreedores) {

    public record Asociacion(String nombre, String nif, String numeroRegistro, String domicilio) {
    }

    /** tipo: INGRESO o GASTO. */
    public record LineaCategoria(String nombre, String tipo, BigDecimal importe) {
    }

    public record LineaCuenta(String nombre, String tipo, BigDecimal saldoInicial, BigDecimal entradas,
                              BigDecimal salidas, BigDecimal saldoFinal) {
    }

    /**
     * Línea del libro diario. ingreso y gasto son lo que suma al resultado; otros, el dinero que se mueve sin
     * cambiarlo (cobros y pagos a socios, traspasos). Solo uno de los tres tiene valor.
     */
    public record Apunte(Integer numero, LocalDate fecha, String tipo, String concepto, String categoria,
                         String cuenta, String socio, BigDecimal ingreso, BigDecimal gasto, BigDecimal otros,
                         boolean justificante) {
    }

    /** saldo positivo = lo que debe el socio; negativo = lo que se le debe. */
    public record LineaSocio(Integer numeroSocio, String nombre, BigDecimal saldo) {
    }

    /** Lo que el local debía pagar y al cierre aún no había pagado. */
    public record LineaAcreedor(LocalDate fecha, String concepto, String categoria, BigDecimal importe) {
    }

    public BigDecimal pendienteDePago() {
        return acreedores.stream().map(LineaAcreedor::importe).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Lo que tiene la asociación al cierre: dinero en cuentas más lo que le deben los socios. */
    public BigDecimal activo() {
        return dineroFinal().add(debenSocios());
    }

    /** Lo que debe al cierre: a socios y pagos pendientes. */
    public BigDecimal pasivo() {
        return seDebeASocios().add(pendienteDePago());
    }

    public BigDecimal patrimonio() {
        return activo().subtract(pasivo());
    }

    public BigDecimal debenSocios() {
        return socios.stream().map(LineaSocio::saldo).filter(s -> s.signum() > 0).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public BigDecimal seDebeASocios() {
        return socios.stream().map(LineaSocio::saldo).filter(s -> s.signum() < 0).reduce(BigDecimal.ZERO, BigDecimal::add)
            .negate();
    }

    public BigDecimal dineroInicial() {
        return cuentas.stream().map(LineaCuenta::saldoInicial).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public BigDecimal dineroFinal() {
        return cuentas.stream().map(LineaCuenta::saldoFinal).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public static String nombreTipo(String tipo) {
        return switch (tipo) {
            case "INGRESO" -> "Ingreso";
            case "GASTO" -> "Gasto";
            case "TRASPASO" -> "Traspaso";
            case "CARGO" -> "Cargo a socio";
            case "ABONO" -> "Abono a socio";
            case "COBRO" -> "Cobro a socio";
            case "GASTO_SOCIO" -> "Gasto adelantado";
            case "PAGO_SOCIO" -> "Pago a socio";
            default -> tipo;
        };
    }

    public static String nombreTipoCuenta(String tipo) {
        return switch (tipo) {
            case "CAJA" -> "Caja";
            case "BANCO" -> "Banco";
            default -> "Otra";
        };
    }
}
