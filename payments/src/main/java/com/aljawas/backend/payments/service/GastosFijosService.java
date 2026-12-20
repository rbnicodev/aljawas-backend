package com.aljawas.backend.payments.service;

import com.aljawas.backend.payments.dto.GastoFijoRequest;
import com.aljawas.backend.payments.dto.GastoFijoResponse;
import com.aljawas.backend.payments.model.Movimiento.Tipo;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.scheduler.Scheduled;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;
import org.jboss.logging.Logger;

/**
 * Gastos que se repiten cada mes: internet que paga un socio, alquiler que sale del banco... Cada día el servidor
 * apunta los del mes en curso cuyo día ya ha llegado. Es idempotente (origen GASTO_FIJO, origen_ref
 * {@code <id>:<AAAA-MM>}): un mes ya apuntado, aunque luego se anulase, no se repite. Cambiar o borrar un gasto
 * fijo no toca lo ya apuntado.
 */
@ApplicationScoped
public class GastosFijosService {

    static final String ORIGEN = "GASTO_FIJO";
    private static final Logger LOG = Logger.getLogger(GastosFijosService.class);
    private static final Locale ES = Locale.of("es", "ES");

    private static final String SELECT = "SELECT g.id, g.concepto, g.importe, g.categoria_id, c.nombre, g.usuario_id, u.nombre, "
        + "g.cuenta_id, ct.nombre, g.dia, g.desde, g.activo, "
        + "(SELECT MAX(SUBSTRING(m.origen_ref FROM POSITION(':' IN m.origen_ref) + 1)) FROM movimientos m "
        + "  WHERE m.local_id = g.local_id AND m.origen = 'GASTO_FIJO' AND m.origen_ref LIKE g.id || ':%' AND NOT m.anulado) "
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
                + "usuario_id, cuenta_id, dia, desde, activo) VALUES (:l, :concepto, :importe, :cat, CAST(:u AS INTEGER), CAST(:c AS INTEGER), :dia, :desde, :activo) "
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
                + "usuario_id = CAST(:u AS INTEGER), cuenta_id = CAST(:c AS INTEGER), dia = :dia, activo = :activo WHERE id = :id AND local_id = :l")
            .setParameter("concepto", req.concepto().trim())
            .setParameter("importe", req.importe())
            .setParameter("cat", req.categoriaId())
            .setParameter("u", req.usuarioId())
            .setParameter("c", req.cuentaId())
            .setParameter("dia", req.dia())
            .setParameter("activo", !Boolean.FALSE.equals(req.activo()))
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

    /** Apunta en todos los locales lo que toque hoy; un local que falle no frena a los demás. */
    @SuppressWarnings("unchecked")
    public void apuntarTodos(LocalDate hoy) {
        List<Number> locales = QuarkusTransaction.requiringNew().call(() ->
            em.createNativeQuery("SELECT DISTINCT local_id FROM gastos_fijos WHERE activo").getResultList());
        for (Number local : locales) {
            try {
                int n = QuarkusTransaction.requiringNew().call(() -> apuntarPendientes(local.intValue(), hoy));
                if (n > 0) {
                    LOG.infof("Gastos fijos apuntados en el local %d: %d", local.intValue(), n);
                }
            } catch (RuntimeException e) {
                LOG.errorf(e, "No se pudieron apuntar los gastos fijos del local %d", local.intValue());
            }
        }
    }

    /**
     * Apunta los gastos fijos activos del mes de {@code hoy} cuyo día ya ha llegado y que aún no estén. Se salta los
     * de socios dados de baja y los de cuentas cerradas. Devuelve cuántos ha apuntado.
     */
    int apuntarPendientes(Integer localId, LocalDate hoy) {
        YearMonth mes = YearMonth.from(hoy);
        String sufijo = " (" + mes.getMonth().getDisplayName(TextStyle.FULL_STANDALONE, ES) + " " + mes.getYear() + ")";
        return em.createNativeQuery("INSERT INTO movimientos (local_id, tipo, estado, fecha, concepto, importe, categoria_id, "
                + "cuenta_id, usuario_id, origen, origen_ref) "
                + "SELECT g.local_id, CASE WHEN g.usuario_id IS NULL THEN 'GASTO' ELSE 'GASTO_SOCIO' END, 'CONFIRMADO', "
                + "  make_date(:anio, :mes, LEAST(g.dia, :diasMes)), LEFT(g.concepto || :sufijo, 255), g.importe, g.categoria_id, "
                + "  g.cuenta_id, g.usuario_id, 'GASTO_FIJO', g.id || ':' || :periodo "
                + "FROM gastos_fijos g "
                + "LEFT JOIN usuarios u ON u.id = g.usuario_id LEFT JOIN cuentas_tesoreria c ON c.id = g.cuenta_id "
                + "WHERE g.local_id = :l AND g.activo AND g.desde <= :inicioMes "
                + "AND LEAST(g.dia, :diasMes) <= :hoy "
                + "AND (g.usuario_id IS NULL OR u.activo) AND (g.cuenta_id IS NULL OR c.activa) "
                + "AND NOT EXISTS (SELECT 1 FROM movimientos m WHERE m.local_id = g.local_id AND m.origen = 'GASTO_FIJO' "
                + "  AND m.origen_ref = g.id || ':' || :periodo)")
            .setParameter("anio", mes.getYear())
            .setParameter("mes", mes.getMonthValue())
            .setParameter("diasMes", mes.lengthOfMonth())
            .setParameter("sufijo", sufijo)
            .setParameter("periodo", mes.toString())
            .setParameter("l", localId)
            .setParameter("inicioMes", Date.valueOf(mes.atDay(1)))
            .setParameter("hoy", hoy.getDayOfMonth())
            .executeUpdate();
    }

    private static GastoFijoResponse aDto(Object[] f) {
        return new GastoFijoResponse(
            ((Number) f[0]).intValue(), (String) f[1], (BigDecimal) f[2], ((Number) f[3]).intValue(), (String) f[4],
            f[5] == null ? null : ((Number) f[5]).intValue(), (String) f[6],
            f[7] == null ? null : ((Number) f[7]).intValue(), (String) f[8],
            ((Number) f[9]).intValue(), YearMonth.from(fecha(f[10])).toString(), (Boolean) f[11], (String) f[12]);
    }

    private static LocalDate fecha(Object o) {
        return o instanceof Date d ? d.toLocalDate() : (LocalDate) o;
    }
}
