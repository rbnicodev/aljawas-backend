package com.aljawas.backend.payments.service;

import com.aljawas.backend.payments.dto.MovimientoResponse;
import com.aljawas.backend.payments.model.Movimiento;
import com.aljawas.backend.payments.service.InformeContable.Apunte;
import com.aljawas.backend.payments.service.InformeContable.Asociacion;
import com.aljawas.backend.payments.service.InformeContable.LineaCategoria;
import com.aljawas.backend.payments.service.InformeContable.LineaCuenta;
import com.aljawas.backend.payments.service.InformeContable.LineaSocio;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.ws.rs.core.Response;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Reúne la contabilidad de un periodo para exportarla. Solo cuenta lo confirmado y no anulado. */
@ApplicationScoped
public class InformeContableService {

    /** Más de diez años en un fichero no tiene sentido y podría tumbar el servidor. */
    private static final long MAXIMO_DIAS = 3700;

    @PersistenceContext
    EntityManager em;

    @Inject
    TesoreriaService tesoreria;

    public InformeContable generar(Integer localId, LocalDate desde, LocalDate hasta, Integer autorId) {
        if (desde.isAfter(hasta)) {
            throw new TesoreriaException(Response.Status.BAD_REQUEST, "RANGO_INVALIDO",
                "La fecha de inicio es posterior a la de fin");
        }
        if (ChronoUnit.DAYS.between(desde, hasta) > MAXIMO_DIAS) {
            throw new TesoreriaException(Response.Status.BAD_REQUEST, "RANGO_INVALIDO", "El periodo es demasiado largo");
        }
        List<LineaCategoria> categorias = categorias(localId, desde, hasta);
        BigDecimal ingresos = suma(categorias, "INGRESO");
        BigDecimal gastos = suma(categorias, "GASTO");
        return new InformeContable(asociacion(localId), desde, hasta, LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES),
            nombreUsuario(autorId), ingresos, gastos, ingresos.subtract(gastos), categorias,
            cuentas(localId, desde, hasta), apuntes(localId, desde, hasta), socios(localId, hasta), acreedores(localId, hasta));
    }

    private Asociacion asociacion(Integer localId) {
        Object[] f = (Object[]) em.createNativeQuery("SELECT nombre, nif, numero_registro, direccion, codigo_postal, "
                + "ciudad, provincia FROM locales WHERE id = :l")
            .setParameter("l", localId)
            .getSingleResult();
        String poblacion = Stream.of((String) f[4], (String) f[5]).filter(InformeContableService::tiene).collect(Collectors.joining(" "));
        String provincia = (String) f[6];
        if (tiene(provincia) && !provincia.equalsIgnoreCase((String) f[5])) {
            poblacion = tiene(poblacion) ? poblacion + " (" + provincia + ")" : provincia;
        }
        String domicilio = Stream.of((String) f[3], poblacion).filter(InformeContableService::tiene).collect(Collectors.joining(", "));
        return new Asociacion((String) f[0], (String) f[1], (String) f[2], domicilio.isEmpty() ? null : domicilio);
    }

    private String nombreUsuario(Integer id) {
        if (id == null) {
            return null;
        }
        List<?> filas = em.createNativeQuery("SELECT nombre FROM usuarios WHERE id = :u").setParameter("u", id)
            .getResultList();
        return filas.isEmpty() ? null : (String) filas.getFirst();
    }

    @SuppressWarnings("unchecked")
    private List<LineaCategoria> categorias(Integer localId, LocalDate desde, LocalDate hasta) {
        List<Object[]> filas = em.createNativeQuery("SELECT c.nombre, c.tipo, SUM(" + TesoreriaService.IMPORTE_RESULTADO + ") "
                + "FROM " + TesoreriaService.DEVENGOS + " m JOIN categorias_contables c ON c.id = m.categoria_id "
                + "WHERE m.fecha BETWEEN :desde AND :hasta "
                + "GROUP BY c.id, c.nombre, c.tipo ORDER BY c.tipo DESC, SUM(" + TesoreriaService.IMPORTE_RESULTADO + ") DESC, c.nombre")
            .setParameter("l", localId).setParameter("desde", desde).setParameter("hasta", hasta)
            .getResultList();
        return filas.stream().map(f -> new LineaCategoria((String) f[0], (String) f[1], (BigDecimal) f[2])).toList();
    }

    private static BigDecimal suma(List<LineaCategoria> lineas, String tipo) {
        return lineas.stream().filter(l -> tipo.equals(l.tipo())).map(LineaCategoria::importe)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Saldo de cada cuenta al empezar el periodo, lo que entra y sale en él y el saldo al acabar. */
    @SuppressWarnings("unchecked")
    private List<LineaCuenta> cuentas(Integer localId, LocalDate desde, LocalDate hasta) {
        List<Object[]> filas = em.createNativeQuery("WITH flujos AS ("
                + "  SELECT m.cuenta_id AS cuenta, m.fecha, "
                + "    CASE WHEN m.tipo IN ('INGRESO', 'COBRO') THEN m.importe ELSE -m.importe END AS v "
                + "  FROM movimientos m WHERE m.local_id = :l AND NOT m.anulado AND m.cuenta_id IS NOT NULL "
                + "  UNION ALL "
                + "  SELECT m.cuenta_destino_id, m.fecha, m.importe "
                + "  FROM movimientos m WHERE m.local_id = :l AND NOT m.anulado AND m.cuenta_destino_id IS NOT NULL) "
                + "SELECT c.nombre, c.tipo, c.activa, "
                + "  c.saldo_inicial + COALESCE(SUM(f.v) FILTER (WHERE f.fecha < :desde), 0), "
                + "  COALESCE(SUM(f.v) FILTER (WHERE f.fecha BETWEEN :desde AND :hasta AND f.v > 0), 0), "
                + "  COALESCE(-SUM(f.v) FILTER (WHERE f.fecha BETWEEN :desde AND :hasta AND f.v < 0), 0) "
                + "FROM cuentas_tesoreria c LEFT JOIN flujos f ON f.cuenta = c.id "
                + "WHERE c.local_id = :l GROUP BY c.id ORDER BY c.orden, c.id")
            .setParameter("l", localId).setParameter("desde", desde).setParameter("hasta", hasta)
            .getResultList();
        List<LineaCuenta> cuentas = new ArrayList<>();
        for (Object[] f : filas) {
            BigDecimal inicial = (BigDecimal) f[3];
            BigDecimal entradas = (BigDecimal) f[4];
            BigDecimal salidas = (BigDecimal) f[5];
            LineaCuenta c = new LineaCuenta((String) f[0], (String) f[1], inicial, entradas, salidas,
                inicial.add(entradas).subtract(salidas));
            // Una cuenta cerrada solo aparece si tuvo dinero en el periodo.
            if (Boolean.TRUE.equals(f[2]) || hayDinero(c)) {
                cuentas.add(c);
            }
        }
        return cuentas;
    }

    private static boolean hayDinero(LineaCuenta c) {
        return c.saldoInicial().signum() != 0 || c.entradas().signum() != 0 || c.salidas().signum() != 0;
    }

    private List<Apunte> apuntes(Integer localId, LocalDate desde, LocalDate hasta) {
        List<Movimiento> movimientos = em.createQuery("FROM Movimiento m WHERE m.localId = :l AND m.anulado = false "
                + "AND m.estado = 'CONFIRMADO' AND m.fecha BETWEEN :desde AND :hasta ORDER BY m.fecha, m.id",
                Movimiento.class)
            .setParameter("l", localId).setParameter("desde", desde).setParameter("hasta", hasta)
            .getResultList();
        return tesoreria.aDtos(movimientos).stream().map(InformeContableService::apunte).toList();
    }

    private static Apunte apunte(MovimientoResponse m) {
        BigDecimal ingreso = null;
        BigDecimal gasto = null;
        BigDecimal otros = null;
        switch (m.tipo()) {
            case "INGRESO", "CARGO" -> ingreso = m.importe();
            case "ABONO" -> ingreso = m.importe().negate();
            case "GASTO", "GASTO_SOCIO" -> gasto = m.importe();
            default -> otros = m.importe();
        }
        String cuenta = m.cuentaDestinoNombre() == null ? m.cuentaNombre()
            : Objects.requireNonNullElse(m.cuentaNombre(), "") + " → " + m.cuentaDestinoNombre();
        return new Apunte(m.id(), m.fecha(), InformeContable.nombreTipo(m.tipo()), m.concepto(), m.categoriaNombre(),
            cuenta, m.usuarioNombre(), ingreso, gasto, otros, m.adjuntoId() != null);
    }

    /** Lo que debe (o se le debe a) cada socio al cerrar el periodo; solo los que no están a cero. */
    @SuppressWarnings("unchecked")
    private List<LineaSocio> socios(Integer localId, LocalDate hasta) {
        List<Object[]> filas = em.createNativeQuery("SELECT u.numero_socio, u.nombre, SUM(" + TesoreriaService.EFECTO_SOCIO
                + ") FROM movimientos m JOIN usuarios u ON u.id = m.usuario_id "
                + "WHERE m.local_id = :l AND NOT m.anulado AND m.fecha <= :hasta "
                + "GROUP BY u.id, u.numero_socio, u.nombre HAVING SUM(" + TesoreriaService.EFECTO_SOCIO + ") <> 0 "
                + "ORDER BY u.numero_socio NULLS LAST, u.nombre")
            .setParameter("l", localId).setParameter("hasta", hasta)
            .getResultList();
        return filas.stream()
            .map(f -> new LineaSocio(f[0] == null ? null : ((Number) f[0]).intValue(), (String) f[1], (BigDecimal) f[2]))
            .toList();
    }

    /**
     * Pagos pendientes al cierre: los que tocaban hasta esa fecha y no se habían pagado (siguen pendientes, o se
     * pagaron después). Los descartados no cuentan.
     */
    @SuppressWarnings("unchecked")
    private List<InformeContable.LineaAcreedor> acreedores(Integer localId, LocalDate hasta) {
        List<Object[]> filas = em.createNativeQuery("SELECT p.fecha, p.concepto, c.nombre, p.importe FROM pagos_pendientes p "
                + "JOIN categorias_contables c ON c.id = p.categoria_id "
                + "LEFT JOIN movimientos m ON m.id = p.movimiento_id "
                + "WHERE p.local_id = :l AND p.fecha <= :hasta "
                + "AND (p.estado = 'PENDIENTE' OR p.estado = 'PAGADO' AND m.fecha > :hasta) "
                + "ORDER BY p.fecha, p.id")
            .setParameter("l", localId).setParameter("hasta", hasta)
            .getResultList();
        return filas.stream().map(f -> new InformeContable.LineaAcreedor(
            f[0] instanceof java.sql.Date d ? d.toLocalDate() : (LocalDate) f[0], (String) f[1], (String) f[2],
            (BigDecimal) f[3])).toList();
    }

    private static boolean tiene(String s) {
        return s != null && !s.isBlank();
    }
}
