package com.aljawas.backend.payments.service;

import com.aljawas.backend.parametros.dto.ActualizarParametroDto;
import com.aljawas.backend.parametros.service.ParametrosService;
import com.aljawas.backend.payments.model.CategoriaContable;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.core.Response;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Cuota mensual de socio: la misma para todo el local (parámetro {@value #PARAMETRO}; 0 = sin cuotas).
 * Cada mes se carga a los socios activos no exentos. Un socio que ya tuvo la cuota de ese mes (aunque se anulase)
 * no la vuelve a recibir.
 */
@ApplicationScoped
public class CuotasService {

    public static final String PARAMETRO = "tesoreria.cuota_mensual";
    private static final Locale ES = Locale.of("es", "ES");

    @PersistenceContext
    EntityManager em;

    @Inject
    ParametrosService parametros;

    @Inject
    TesoreriaService tesoreria;

    public BigDecimal cuota(Integer localId) {
        return parametros.decimal(localId, PARAMETRO).orElse(BigDecimal.ZERO);
    }

    @Transactional
    public BigDecimal fijarCuota(Integer localId, BigDecimal importe) {
        parametros.actualizar(localId, PARAMETRO, new ActualizarParametroDto(importe.toPlainString(), null, null))
            .orElseThrow(() -> TesoreriaException.noEncontrado("Parámetro de cuota"));
        return cuota(localId);
    }

    /** Genera la cuota del mes para quien no la tenga. Devuelve cuántas se han creado. */
    @Transactional
    public int generar(Integer localId, YearMonth periodo, Integer autorId) {
        BigDecimal importe = cuota(localId);
        if (importe.signum() <= 0) {
            throw new TesoreriaException(Response.Status.CONFLICT, "SIN_CUOTA", "El local no tiene cuota mensual");
        }
        if (periodo.isAfter(YearMonth.now())) {
            throw TesoreriaException.invalido("No se pueden generar cuotas de meses futuros");
        }
        return em.createNativeQuery("INSERT INTO movimientos (local_id, tipo, fecha, concepto, importe, categoria_id, "
                + "usuario_id, origen, origen_ref, lote, registrado_por) "
                + "SELECT u.local_id, 'CARGO', :fecha, :concepto, :importe, :categoria, u.id, 'CUOTA', :periodo, :lote, :autor "
                + "FROM usuarios u WHERE u.local_id = :l AND u.activo AND NOT COALESCE(u.es_god, false) "
                + "AND NOT u.exento_cuota AND u.fecha_creacion < :finMes "
                + "AND NOT EXISTS (SELECT 1 FROM movimientos m WHERE m.local_id = u.local_id AND m.usuario_id = u.id "
                + "  AND m.origen = 'CUOTA' AND m.origen_ref = :periodo)")
            .setParameter("fecha", periodo.atDay(1))
            .setParameter("concepto", concepto(periodo))
            .setParameter("importe", importe)
            .setParameter("categoria", tesoreria.categoriaDeSistema(CategoriaContable.CUOTAS))
            .setParameter("periodo", periodo.toString())
            .setParameter("lote", UUID.randomUUID().toString())
            .setParameter("autor", autorId)
            .setParameter("l", localId)
            .setParameter("finMes", periodo.plusMonths(1).atDay(1).atStartOfDay())
            .executeUpdate();
    }

    /** Locales con cuota mensual configurada. */
    @SuppressWarnings("unchecked")
    public List<Integer> localesConCuota() {
        return ((List<Number>) em.createNativeQuery("SELECT local_id FROM parametros WHERE clave = :c "
                + "AND CAST(valor AS NUMERIC) > 0")
            .setParameter("c", PARAMETRO)
            .getResultList()).stream().map(Number::intValue).toList();
    }

    static String concepto(YearMonth periodo) {
        return "Cuota de " + periodo.getMonth().getDisplayName(TextStyle.FULL_STANDALONE, ES) + " " + periodo.getYear();
    }
}
