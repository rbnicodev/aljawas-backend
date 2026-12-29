package com.aljawas.backend.payments.service;

import com.aljawas.backend.payments.dto.GastoFijoRequest;
import com.aljawas.backend.payments.dto.GastoFijoResponse;
import com.aljawas.backend.payments.dto.MovimientoRequest;
import com.aljawas.backend.payments.dto.MovimientoResponse;
import com.aljawas.backend.payments.dto.PagarPendienteRequest;
import com.aljawas.backend.payments.dto.PagoPendienteResponse;
import com.aljawas.backend.payments.model.Movimiento;
import com.aljawas.backend.payments.model.Movimiento.Tipo;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.scheduler.Scheduled;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.core.Response;
import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;
import org.jboss.logging.Logger;

/**
 * Gastos que se repiten cada mes: internet que paga un socio, alquiler del local... Cada día el servidor procesa
 * los del mes en curso cuyo día ya ha llegado:
 * <ul>
 *   <li>los que paga un socio se le abonan (gasto de socio ya aprobado);</li>
 *   <li>los del local domiciliados ({@code pago_automatico}) se apuntan como gasto de su cuenta;</li>
 *   <li>los demás del local crean un <b>pago pendiente</b>: lo que se debe, sin tocar ninguna cuenta hasta que se
 *       paga de verdad ({@link #pagar}).</li>
 * </ul>
 * Es idempotente por gasto fijo y mes (origen GASTO_FIJO, origen_ref {@code <id>:<AAAA-MM>} en movimientos, o
 * gasto_fijo_id + periodo en pagos pendientes): un mes ya generado, aunque luego se anulase o descartase, no se
 * repite. Cambiar o borrar un gasto fijo no toca lo ya generado.
 */
@ApplicationScoped
public class GastosFijosService {

    static final String ORIGEN = "GASTO_FIJO";
    private static final Logger LOG = Logger.getLogger(GastosFijosService.class);
    private static final Locale ES = Locale.of("es", "ES");

    private static final String SELECT = "SELECT g.id, g.concepto, g.importe, g.categoria_id, c.nombre, g.usuario_id, u.nombre, "
        + "g.cuenta_id, ct.nombre, g.dia, g.desde, g.activo, g.pago_automatico, "
        + "GREATEST((SELECT MAX(SUBSTRING(m.origen_ref FROM POSITION(':' IN m.origen_ref) + 1)) FROM movimientos m "
        + "  WHERE m.local_id = g.local_id AND m.origen = 'GASTO_FIJO' AND m.origen_ref LIKE g.id || ':%' AND NOT m.anulado), "
        + "  (SELECT MAX(p.periodo) FROM pagos_pendientes p WHERE p.gasto_fijo_id = g.id AND p.estado <> 'DESCARTADO')) "
        + "FROM gastos_fijos g JOIN categorias_contables c ON c.id = g.categoria_id "
        + "LEFT JOIN usuarios u ON u.id = g.usuario_id LEFT JOIN cuentas_tesoreria ct ON ct.id = g.cuenta_id ";

    @PersistenceContext
    EntityManager em;

    @Inject
    TesoreriaService tesoreria;

    @SuppressWarnings("unchecked")
    public List<GastoFijoResponse> listar(Integer localId) {
        return ((List<Object[]>) em.createNativeQuery(SELECT + "WHERE g.local_id = :l ORDER BY g.activo DESC, g.dia, g.concepto")
            .setParameter("l", localId).getResultList()).stream().map(GastosFijosService::aDto).toList();
    }

    public GastoFijoResponse uno(Integer localId, Integer id) {
        @SuppressWarnings("unchecked")
        List<Object[]> filas = em.createNativeQuery(SELECT + "WHERE g.local_id = :l AND g.id = :id")
            .setParameter("l", localId).setParameter("id", id).getResultList();
        if (filas.isEmpty()) {
            throw TesoreriaException.noEncontrado("Gasto fijo");
        }
        return aDto(filas.get(0));
    }

    /** Crea el gasto fijo y, si toca, apunta ya el de este mes. */
    @Transactional
    public GastoFijoResponse crear(Integer localId, GastoFijoRequest req, LocalDate hoy) {
        validar(localId, req);
        YearMonth desde = Boolean.FALSE.equals(req.esteMes()) ? YearMonth.from(hoy).plusMonths(1) : YearMonth.from(hoy);
        Number id = (Number) em.createNativeQuery("INSERT INTO gastos_fijos (local_id, concepto, importe, categoria_id, "
                + "usuario_id, cuenta_id, dia, desde, activo, pago_automatico) "
                + "VALUES (:l, :concepto, :importe, :cat, CAST(:u AS INTEGER), CAST(:c AS INTEGER), :dia, :desde, :activo, :auto) "
                + "RETURNING id")
            .setParameter("l", localId)
            .setParameter("concepto", req.concepto().trim())
            .setParameter("importe", req.importe())
            .setParameter("cat", req.categoriaId())
            .setParameter("u", req.usuarioId())
            .setParameter("c", req.cuentaId())
            .setParameter("dia", req.dia())
            .setParameter("desde", Date.valueOf(desde.atDay(1)))
            .setParameter("activo", !Boolean.FALSE.equals(req.activo()))
            .setParameter("auto", pagoAutomatico(req))
            .getSingleResult();
        apuntarPendientes(localId, hoy);
        return uno(localId, id.intValue());
    }

    /** Cambia el gasto fijo para los meses que vienen (y el actual si aún no se ha apuntado). */
    @Transactional
    public GastoFijoResponse actualizar(Integer localId, Integer id, GastoFijoRequest req, LocalDate hoy) {
        uno(localId, id);
        validar(localId, req);
        em.createNativeQuery("UPDATE gastos_fijos SET concepto = :concepto, importe = :importe, categoria_id = :cat, "
                + "usuario_id = CAST(:u AS INTEGER), cuenta_id = CAST(:c AS INTEGER), dia = :dia, activo = :activo, "
                + "pago_automatico = :auto WHERE id = :id AND local_id = :l")
            .setParameter("concepto", req.concepto().trim())
            .setParameter("importe", req.importe())
            .setParameter("cat", req.categoriaId())
            .setParameter("u", req.usuarioId())
            .setParameter("c", req.cuentaId())
            .setParameter("dia", req.dia())
            .setParameter("activo", !Boolean.FALSE.equals(req.activo()))
            .setParameter("auto", pagoAutomatico(req))
            .setParameter("id", id)
            .setParameter("l", localId)
            .executeUpdate();
        apuntarPendientes(localId, hoy);
        return uno(localId, id);
    }

    @Transactional
    public void borrar(Integer localId, Integer id) {
        if (em.createNativeQuery("DELETE FROM gastos_fijos WHERE id = :id AND local_id = :l")
                .setParameter("id", id).setParameter("l", localId).executeUpdate() == 0) {
            throw TesoreriaException.noEncontrado("Gasto fijo");
        }
    }

    private static boolean pagoAutomatico(GastoFijoRequest req) {
        return req.cuentaId() != null && Boolean.TRUE.equals(req.pagoAutomatico());
    }

    private void validar(Integer localId, GastoFijoRequest req) {
        if ((req.usuarioId() == null) == (req.cuentaId() == null)) {
            throw TesoreriaException.invalido("Indica quién lo paga: un socio o una cuenta del local");
        }
        tesoreria.categoriaUtilizable(localId, req.categoriaId(), Tipo.GASTO);
        if (req.usuarioId() != null) {
            tesoreria.verificarSocio(localId, req.usuarioId());
        } else {
            tesoreria.cuentaUtilizable(localId, req.cuentaId());
        }
    }

    @Scheduled(cron = "{aljawas.tesoreria.cron-gastos-fijos:0 20 3 * * ?}", identity = "gastos-fijos")
    void programado() {
        apuntarTodos(LocalDate.now());
    }

    /** Días de margen a principios de mes para apuntar lo que quedara del anterior (servidor parado el último día). */
    private static final int DIAS_REPASO = 3;

    /**
     * Apunta en todos los locales activos lo que toque hoy y, los primeros días del mes, lo que faltara del anterior.
     * Un local que falle no frena a los demás.
     */
    @SuppressWarnings("unchecked")
    public void apuntarTodos(LocalDate hoy) {
        List<Number> locales = QuarkusTransaction.requiringNew().call(() ->
            em.createNativeQuery("SELECT DISTINCT local_id FROM gastos_fijos WHERE activo "
                + "AND local_id IN (SELECT id FROM locales WHERE activo)").getResultList());
        for (Number local : locales) {
            try {
                int n = QuarkusTransaction.requiringNew().call(() ->
                    (hoy.getDayOfMonth() <= DIAS_REPASO
                        ? apuntarPendientes(local.intValue(), hoy.withDayOfMonth(1).minusDays(1)) : 0)
                        + apuntarPendientes(local.intValue(), hoy));
                if (n > 0) {
                    LOG.infof("Gastos fijos apuntados en el local %d: %d", local.intValue(), n);
                }
            } catch (RuntimeException e) {
                LOG.errorf(e, "No se pudieron apuntar los gastos fijos del local %d", local.intValue());
            }
        }
    }

    /** Ya generado este mes, como movimiento (aunque anulado) o como pago pendiente (aunque descartado). */
    private static final String YA_GENERADO = "(EXISTS (SELECT 1 FROM movimientos m WHERE m.local_id = g.local_id "
        + "  AND m.origen = 'GASTO_FIJO' AND m.origen_ref = g.id || ':' || :periodo) "
        + " OR EXISTS (SELECT 1 FROM pagos_pendientes p WHERE p.gasto_fijo_id = g.id AND p.periodo = :periodo))";

    private static final String TOCA = "g.local_id = :l AND g.activo AND g.desde <= :inicioMes "
        + "AND LEAST(g.dia, :diasMes) <= :hoy AND NOT " + YA_GENERADO;

    /**
     * Procesa los gastos fijos activos del mes de {@code hoy} cuyo día ya ha llegado y que aún no estén. Los de socios
     * dados de baja y los domiciliados de cuentas cerradas se saltan. Devuelve cuántos ha generado.
     */
    int apuntarPendientes(Integer localId, LocalDate hoy) {
        YearMonth mes = YearMonth.from(hoy);
        String sufijo = " (" + mes.getMonth().getDisplayName(TextStyle.FULL_STANDALONE, ES) + " " + mes.getYear() + ")";
        int pendientes = parametros(em.createNativeQuery("INSERT INTO pagos_pendientes (local_id, gasto_fijo_id, periodo, "
                + "fecha, concepto, importe, categoria_id, cuenta_id) "
                + "SELECT g.local_id, g.id, :periodo, make_date(:anio, :mes, LEAST(g.dia, :diasMes)), "
                + "  LEFT(g.concepto || :sufijo, 255), g.importe, g.categoria_id, g.cuenta_id "
                + "FROM gastos_fijos g WHERE g.cuenta_id IS NOT NULL AND NOT g.pago_automatico AND " + TOCA), mes, sufijo, localId, hoy)
            .executeUpdate();
        int apuntes = parametros(em.createNativeQuery("INSERT INTO movimientos (local_id, tipo, estado, fecha, concepto, importe, "
                + "categoria_id, cuenta_id, usuario_id, origen, origen_ref) "
                + "SELECT g.local_id, CASE WHEN g.usuario_id IS NULL THEN 'GASTO' ELSE 'GASTO_SOCIO' END, 'CONFIRMADO', "
                + "  make_date(:anio, :mes, LEAST(g.dia, :diasMes)), LEFT(g.concepto || :sufijo, 255), g.importe, g.categoria_id, "
                + "  g.cuenta_id, g.usuario_id, 'GASTO_FIJO', g.id || ':' || :periodo "
                + "FROM gastos_fijos g "
                + "LEFT JOIN usuarios u ON u.id = g.usuario_id LEFT JOIN cuentas_tesoreria c ON c.id = g.cuenta_id "
                + "WHERE (g.usuario_id IS NOT NULL AND u.activo OR g.pago_automatico AND c.activa) AND " + TOCA), mes, sufijo, localId, hoy)
            .executeUpdate();
        return pendientes + apuntes;
    }

    private static Query parametros(Query q, YearMonth mes, String sufijo, Integer localId, LocalDate hoy) {
        return q.setParameter("anio", mes.getYear())
            .setParameter("mes", mes.getMonthValue())
            .setParameter("diasMes", mes.lengthOfMonth())
            .setParameter("sufijo", sufijo)
            .setParameter("periodo", mes.toString())
            .setParameter("l", localId)
            .setParameter("inicioMes", Date.valueOf(mes.atDay(1)))
            .setParameter("hoy", hoy.getDayOfMonth());
    }

    // ========== PAGOS PENDIENTES ==========

    private static final String SELECT_PENDIENTE = "SELECT p.id, p.gasto_fijo_id, p.periodo, p.fecha, p.concepto, p.importe, "
        + "p.categoria_id, c.nombre, p.cuenta_id, ct.nombre FROM pagos_pendientes p "
        + "JOIN categorias_contables c ON c.id = p.categoria_id LEFT JOIN cuentas_tesoreria ct ON ct.id = p.cuenta_id ";

    /** Lo que el local debe y aún no ha pagado, lo más antiguo primero. */
    @SuppressWarnings("unchecked")
    public List<PagoPendienteResponse> pendientes(Integer localId) {
        return ((List<Object[]>) em.createNativeQuery(SELECT_PENDIENTE + "WHERE p.local_id = :l AND p.estado = 'PENDIENTE' "
                + "ORDER BY p.fecha, p.id")
            .setParameter("l", localId).getResultList()).stream().map(GastosFijosService::aPendiente).toList();
    }

    /** Se ha pagado: ahora sí se apunta el gasto, con la cuenta, la fecha y el importe reales. */
    @Transactional
    public MovimientoResponse pagar(Integer localId, Integer id, Integer autorId, PagarPendienteRequest req) {
        PagoPendienteResponse p = bloquearPendiente(localId, id);
        BigDecimal importe = req.importe() == null ? p.importe() : req.importe();
        MovimientoResponse gasto = tesoreria.registrar(localId, autorId, new MovimientoRequest("GASTO", req.fecha(),
            p.concepto(), null, importe, p.categoriaId(), req.cuentaId(), null, null, null));
        if (p.gastoFijoId() != null) {
            em.createNativeQuery("UPDATE movimientos SET origen = 'GASTO_FIJO', origen_ref = :ref WHERE id = :id")
                .setParameter("ref", p.gastoFijoId() + ":" + p.periodo()).setParameter("id", gasto.id()).executeUpdate();
        }
        resolver(id, "PAGADO", gasto.id(), autorId, null);
        Movimiento m = tesoreria.movimiento(localId, gasto.id());
        em.refresh(m);
        return tesoreria.aDto(m);
    }

    /** No hay que pagarlo (ese mes no se cobró, se pagó por otro lado...). */
    @Transactional
    public void descartar(Integer localId, Integer id, Integer autorId, String motivo) {
        bloquearPendiente(localId, id);
        resolver(id, "DESCARTADO", null, autorId, motivo);
    }

    private PagoPendienteResponse bloquearPendiente(Integer localId, Integer id) {
        @SuppressWarnings("unchecked")
        List<Object[]> filas = em.createNativeQuery(SELECT_PENDIENTE + "WHERE p.local_id = :l AND p.id = :id FOR UPDATE OF p")
            .setParameter("l", localId).setParameter("id", id).getResultList();
        if (filas.isEmpty()) {
            throw TesoreriaException.noEncontrado("Pago pendiente");
        }
        String estado = (String) em.createNativeQuery("SELECT estado FROM pagos_pendientes WHERE id = :id")
            .setParameter("id", id).getSingleResult();
        if (!"PENDIENTE".equals(estado)) {
            throw new TesoreriaException(Response.Status.CONFLICT, "YA_RESUELTO", "Ese pago ya no está pendiente");
        }
        return aPendiente(filas.get(0));
    }

    private void resolver(Integer id, String estado, Integer movimientoId, Integer autorId, String motivo) {
        em.createNativeQuery("UPDATE pagos_pendientes SET estado = :e, movimiento_id = CAST(:m AS INTEGER), "
                + "resuelto_por = CAST(:a AS INTEGER), fecha_resolucion = CURRENT_TIMESTAMP, motivo = CAST(:motivo AS VARCHAR) "
                + "WHERE id = :id")
            .setParameter("e", estado).setParameter("m", movimientoId).setParameter("a", autorId)
            .setParameter("motivo", motivo).setParameter("id", id).executeUpdate();
    }

    private static PagoPendienteResponse aPendiente(Object[] f) {
        return new PagoPendienteResponse(((Number) f[0]).intValue(), f[1] == null ? null : ((Number) f[1]).intValue(),
            (String) f[2], fecha(f[3]), (String) f[4], (BigDecimal) f[5], ((Number) f[6]).intValue(), (String) f[7],
            f[8] == null ? null : ((Number) f[8]).intValue(), (String) f[9]);
    }

    private static GastoFijoResponse aDto(Object[] f) {
        return new GastoFijoResponse(
            ((Number) f[0]).intValue(), (String) f[1], (BigDecimal) f[2], ((Number) f[3]).intValue(), (String) f[4],
            f[5] == null ? null : ((Number) f[5]).intValue(), (String) f[6],
            f[7] == null ? null : ((Number) f[7]).intValue(), (String) f[8],
            ((Number) f[9]).intValue(), YearMonth.from(fecha(f[10])).toString(), (Boolean) f[11], (Boolean) f[12],
            (String) f[13]);
    }

    private static LocalDate fecha(Object o) {
        return o instanceof Date d ? d.toLocalDate() : (LocalDate) o;
    }
}
