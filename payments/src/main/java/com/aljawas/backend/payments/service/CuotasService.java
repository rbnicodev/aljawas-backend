package com.aljawas.backend.payments.service;

import com.aljawas.backend.parametros.dto.ActualizarParametroDto;
import com.aljawas.backend.parametros.service.ParametrosService;
import com.aljawas.backend.payments.dto.CuotaResponse;
import com.aljawas.backend.payments.model.CategoriaContable;
import com.aljawas.backend.payments.model.Movimiento;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * Cuota mensual de socio: la misma para todo el local (parámetro {@value #PARAMETRO}; 0 = sin cuotas).
 * Un cambio vale desde un mes ({@value #PARAMETRO_DESDE}); antes sigue valiendo la anterior ({@value #PARAMETRO_ANTERIOR}).
 * Cada día el servidor carga la del mes en curso a los socios activos no exentos que no la tengan; la del mes siguiente,
 * desde un día del anterior ({@value #PARAMETRO_DIA}), para quien la paga por adelantado. Un socio que ya tuvo
 * la cuota de ese mes (aunque se anulase, o apuntada a mano con la categoría Cuotas) no la vuelve a recibir, y la base
 * de datos impide dos cuotas vigentes del mismo socio y mes.
 */
@ApplicationScoped
public class CuotasService {

    private static final String MOTIVO_SIN_CUOTA = "Este mes no hay cuota";
    public static final String PARAMETRO = "tesoreria.cuota_mensual";
    public static final String PARAMETRO_DESDE = "tesoreria.cuota_desde";
    public static final String PARAMETRO_ANTERIOR = "tesoreria.cuota_anterior";
    /** Día del mes anterior en que se carga la cuota (0 = no se adelanta: el día 1 de su mes). */
    public static final String PARAMETRO_DIA = "tesoreria.dia_carga_cuota";
    private static final Locale ES = Locale.of("es", "ES");

    @PersistenceContext
    EntityManager em;

    @Inject
    ParametrosService parametros;

    @Inject
    TesoreriaService tesoreria;

    /** La cuota que vale este mes. */
    public BigDecimal cuota(Integer localId) {
        return importeDe(localId, YearMonth.now());
    }

    /** La cuota que vale en un mes, teniendo en cuenta un cambio programado. */
    public BigDecimal importeDe(Integer localId, YearMonth periodo) {
        BigDecimal nueva = parametros.decimal(localId, PARAMETRO).orElse(BigDecimal.ZERO);
        Optional<YearMonth> desde = desde(localId);
        if (desde.isPresent() && periodo.isBefore(desde.get())) {
            return parametros.decimal(localId, PARAMETRO_ANTERIOR).orElse(BigDecimal.ZERO);
        }
        return nueva;
    }

    public CuotaResponse estado(Integer localId) {
        YearMonth mes = YearMonth.now();
        Optional<YearMonth> desde = desde(localId).filter(d -> d.isAfter(mes));
        return new CuotaResponse(cuota(localId),
            desde.map(d -> parametros.decimal(localId, PARAMETRO).orElse(BigDecimal.ZERO)).orElse(null),
            desde.map(YearMonth::toString).orElse(null), mes.toString(), cargadas(localId, mes),
            diaCarga(localId), cargadas(localId, mes.plusMonths(1)));
    }

    private long cargadas(Integer localId, YearMonth periodo) {
        return ((Number) em.createNativeQuery("SELECT count(*) FROM movimientos WHERE local_id = :l "
                + "AND origen = :o AND origen_ref = :p AND NOT anulado")
            .setParameter("l", localId)
            .setParameter("o", Movimiento.ORIGEN_CUOTA)
            .setParameter("p", periodo.toString())
            .getSingleResult()).longValue();
    }

    private int diaCarga(Integer localId) {
        return parametros.entero(localId, PARAMETRO_DIA).orElse(0);
    }

    /** Cambia el día de carga; las cuotas ya cargadas se quedan como están. */
    @Transactional
    public CuotaResponse fijarDiaCarga(Integer localId, int dia) {
        guardar(localId, PARAMETRO_DIA, String.valueOf(dia));
        return estado(localId);
    }

    /**
     * Cambia la cuota desde un mes (por defecto, el que viene); los meses anteriores conservan la que valía.
     * Las cuotas automáticas ya cargadas de los meses a los que afecta (el actual o el siguiente, si se cargó por
     * adelantado) pasan al importe nuevo (con 0, se anulan).
     */
    @Transactional
    public CuotaResponse fijarCuota(Integer localId, BigDecimal importe, String desdeTexto, Integer autorId) {
        YearMonth mes = YearMonth.now();
        YearMonth desde = desdeTexto == null ? mes.plusMonths(1) : mesValido(desdeTexto);
        if (desde.isBefore(mes)) {
            throw TesoreriaException.invalido("La cuota nueva no puede empezar en un mes pasado");
        }
        BigDecimal vigente = cuota(localId);
        BigDecimal vigenteSiguiente = importeDe(localId, mes.plusMonths(1));
        guardar(localId, PARAMETRO_ANTERIOR, vigente.toPlainString());
        guardar(localId, PARAMETRO, importe.toPlainString());
        guardar(localId, PARAMETRO_DESDE, desde.toString());
        ajustarCargadas(localId, mes, vigente, autorId);
        ajustarCargadas(localId, mes.plusMonths(1), vigenteSiguiente, autorId);
        return estado(localId);
    }

    /** Pone las cuotas automáticas ya cargadas de un mes al importe que vale ahora, si ha cambiado. */
    private void ajustarCargadas(Integer localId, YearMonth periodo, BigDecimal anterior, Integer autorId) {
        BigDecimal importe = importeDe(localId, periodo);
        if (importe.compareTo(anterior) == 0) {
            return;
        }
        if (importe.signum() > 0) {
            em.createNativeQuery("UPDATE movimientos SET importe = :i WHERE local_id = :l AND origen = :o "
                    + "AND origen_ref = :p AND lote IS NOT NULL AND NOT anulado")
                .setParameter("i", importe)
                .setParameter("l", localId)
                .setParameter("o", Movimiento.ORIGEN_CUOTA)
                .setParameter("p", periodo.toString())
                .executeUpdate();
        } else {
            em.createNativeQuery("UPDATE movimientos SET anulado = true, anulado_por = :a, "
                    + "fecha_anulacion = CURRENT_TIMESTAMP, motivo_anulacion = :motivo "
                    + "WHERE local_id = :l AND origen = :o AND origen_ref = :p AND lote IS NOT NULL AND NOT anulado")
                .setParameter("a", autorId)
                .setParameter("motivo", MOTIVO_SIN_CUOTA)
                .setParameter("l", localId)
                .setParameter("o", Movimiento.ORIGEN_CUOTA)
                .setParameter("p", periodo.toString())
                .executeUpdate();
        }
    }

    /** Lo que toca cargar hoy: la cuota del mes y, si ya ha llegado el día fijado, la del siguiente. */
    @Transactional
    public int generarPendientes(Integer localId, LocalDate hoy) {
        YearMonth mes = YearMonth.from(hoy);
        int dia = diaCarga(localId);
        int creadas = cargar(localId, mes);
        // En meses más cortos, el último día
        boolean toca = dia > 0 && hoy.getDayOfMonth() >= Math.min(dia, mes.lengthOfMonth());
        return toca ? creadas + cargar(localId, mes.plusMonths(1)) : creadas;
    }

    /** Carga la cuota de un mes ya empezado (ver {@link #cargar}). */
    @Transactional
    public int generar(Integer localId, YearMonth periodo) {
        return periodo.isAfter(YearMonth.now()) ? 0 : cargar(localId, periodo);
    }

    /**
     * Carga la cuota del mes a quien no la tenga ni la haya tenido; las que se anularon por poner la cuota a 0 no
     * cuentan, para poder rectificar. Devuelve cuántas se han creado.
     */
    private int cargar(Integer localId, YearMonth periodo) {
        BigDecimal importe = importeDe(localId, periodo);
        if (importe.signum() <= 0) {
            return 0;
        }
        return em.createNativeQuery("INSERT INTO movimientos (local_id, tipo, fecha, concepto, importe, categoria_id, "
                + "usuario_id, origen, origen_ref, lote) "
                + "SELECT u.local_id, 'CARGO', :fecha, :concepto, :importe, :categoria, u.id, 'CUOTA', :periodo, :lote "
                + "FROM usuarios u WHERE u.local_id = :l AND u.activo AND NOT COALESCE(u.es_god, false) "
                + "AND NOT u.exento_cuota AND u.fecha_creacion < :finMes "
                + "AND NOT EXISTS (SELECT 1 FROM movimientos m WHERE m.local_id = u.local_id AND m.usuario_id = u.id "
                + "  AND m.origen = 'CUOTA' AND m.origen_ref = :periodo "
                + "  AND m.motivo_anulacion IS DISTINCT FROM :motivo) "
                + "ON CONFLICT (local_id, usuario_id, origen_ref) WHERE origen = 'CUOTA' AND NOT anulado DO NOTHING")
            .setParameter("fecha", periodo.atDay(1))
            .setParameter("concepto", concepto(periodo))
            .setParameter("importe", importe)
            .setParameter("categoria", tesoreria.categoriaDeSistema(CategoriaContable.CUOTAS))
            .setParameter("periodo", periodo.toString())
            .setParameter("motivo", MOTIVO_SIN_CUOTA)
            .setParameter("lote", UUID.randomUUID().toString())
            .setParameter("l", localId)
            .setParameter("finMes", periodo.plusMonths(1).atDay(1).atStartOfDay())
            .executeUpdate();
    }

    /** Locales activos con cuota mensual configurada (ahora o programada). */
    @SuppressWarnings("unchecked")
    public List<Integer> localesConCuota() {
        return ((List<Number>) em.createNativeQuery("SELECT DISTINCT local_id FROM parametros WHERE clave IN (:c, :a) "
                + "AND CAST(valor AS NUMERIC) > 0 AND local_id IN (SELECT id FROM locales WHERE activo)")
            .setParameter("c", PARAMETRO)
            .setParameter("a", PARAMETRO_ANTERIOR)
            .getResultList()).stream().map(Number::intValue).toList();
    }

    public static String concepto(YearMonth periodo) {
        return "Cuota de " + periodo.getMonth().getDisplayName(TextStyle.FULL_STANDALONE, ES) + " " + periodo.getYear();
    }

    private Optional<YearMonth> desde(Integer localId) {
        return parametros.texto(localId, PARAMETRO_DESDE).filter(t -> !t.isBlank()).map(YearMonth::parse);
    }

    private void guardar(Integer localId, String clave, String valor) {
        parametros.actualizar(localId, clave, new ActualizarParametroDto(valor, null, null))
            .orElseThrow(() -> TesoreriaException.noEncontrado("Parámetro " + clave));
    }

    private static YearMonth mesValido(String texto) {
        try {
            return YearMonth.parse(texto);
        } catch (DateTimeParseException e) {
            throw TesoreriaException.invalido("El mes debe ser AAAA-MM");
        }
    }
}
