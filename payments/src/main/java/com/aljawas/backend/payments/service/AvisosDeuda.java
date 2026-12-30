package com.aljawas.backend.payments.service;

import static com.aljawas.backend.mail.Html.escapar;

import com.aljawas.backend.shared.ajustes.Ajuste;
import com.aljawas.backend.shared.ajustes.Ajustes;
import com.aljawas.backend.mail.EmailException;
import com.aljawas.backend.mail.EmailService;
import com.aljawas.backend.mail.ResultadoEnvio;
import com.aljawas.backend.parametros.dto.ActualizarParametroDto;
import com.aljawas.backend.parametros.service.ParametrosService;
import com.aljawas.backend.payments.model.Movimiento;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.scheduler.Scheduled;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Aviso por email a los socios que deben dinero a la asociación. Se envía solo un día al mes (parámetro
 * {@value #CLAVE}; 0 = desactivado; en meses más cortos, el último día) y una vez por local y mes; si el servidor
 * estuvo parado o no salió ningún email, se reintenta durante {@value #MARGEN_DIAS} días más. Tesorería puede además
 * enviarlo a mano cuando quiera.
 */
@ApplicationScoped
public class AvisosDeuda {

    public static final String CLAVE = "tesoreria.dia_aviso_deudas";
    static final String TIPO = "DEUDAS";
    static final int MARGEN_DIAS = 2;
    private static final Locale ES = Locale.forLanguageTag("es-ES");
    private static final Logger LOG = Logger.getLogger(AvisosDeuda.class);

    @Inject
    EntityManager em;

    @Inject
    ParametrosService parametros;

    @Inject
    Ajustes ajustes;

    @Inject
    TesoreriaService tesoreria;

    @Inject
    NotificacionesPago notificaciones;

    @Inject
    EmailService email;

    @ConfigProperty(name = "aljawas.frontend.base-url", defaultValue = "http://localhost:4321")
    String frontendBaseUrl;

    public record Configuracion(int dia, LocalDateTime ultimoEnvio, Integer ultimoEnviados) {
    }

    public int dia(Integer localId) {
        return parametros.entero(localId, CLAVE).orElse(0);
    }

    public Configuracion configuracion(Integer localId) {
        List<?> ultimo = QuarkusTransaction.requiringNew().call(() -> em.createNativeQuery(
                "SELECT enviado_en, enviados FROM avisos_enviados WHERE local_id = :l AND tipo = :t "
                    + "ORDER BY enviado_en DESC LIMIT 1")
            .setParameter("l", localId).setParameter("t", TIPO).getResultList());
        Object[] u = ultimo.isEmpty() ? null : (Object[]) ultimo.getFirst();
        return new Configuracion(dia(localId), u == null ? null : instante(u[0]),
            u == null ? null : ((Number) u[1]).intValue());
    }

    public Configuracion fijarDia(Integer localId, int dia) {
        if (dia < 0 || dia > 31) {
            throw TesoreriaException.invalido("El día debe estar entre 1 y 31, o 0 para no enviarlo");
        }
        parametros.actualizar(localId, CLAVE, new ActualizarParametroDto(String.valueOf(dia), null, null))
            .orElseThrow(() -> TesoreriaException.noEncontrado("Parámetro de aviso de deudas"));
        return configuracion(localId);
    }

    /** Se comprueba cada hora: la hora de envío la fija el god ({@link Ajuste#AVISOS_HORA}). */
    @Scheduled(cron = "{aljawas.tesoreria.cron-aviso-deudas:0 5 * * * ?}", identity = "aviso-deudas")
    void programado() {
        if (!ajustes.activo(Ajuste.AVISOS_ACTIVOS) || LocalTime.now().getHour() != ajustes.entero(Ajuste.AVISOS_HORA)) {
            return;
        }
        enviarSiToca(LocalDate.now());
    }

    /** Envía el aviso del mes a los locales a los que les toca hoy y aún no lo recibieron. */
    public void enviarSiToca(LocalDate hoy) {
        List<?> locales = QuarkusTransaction.requiringNew().call(() ->
            em.createNativeQuery("SELECT id FROM locales WHERE activo ORDER BY id").getResultList());
        String periodo = YearMonth.from(hoy).toString();
        for (Object id : locales) {
            Integer local = ((Number) id).intValue();
            try {
                int dia = dia(local);
                if (dia <= 0) {
                    continue;
                }
                int diaEfectivo = Math.min(dia, hoy.lengthOfMonth());
                if (hoy.getDayOfMonth() < diaEfectivo || hoy.getDayOfMonth() > diaEfectivo + MARGEN_DIAS
                        || yaEnviado(local, periodo)) {
                    continue;
                }
                ResultadoEnvio r = enviarAhora(local, hoy);
                // Si no salió ninguno (correo caído), se reintenta mañana dentro del margen
                if (r.enviados() > 0 || r.fallidos() == 0) {
                    registrar(local, periodo, r);
                    LOG.infof("Aviso de deudas de %s del local %d: %d enviados, %d fallidos", periodo, local,
                        r.enviados(), r.fallidos());
                }
            } catch (RuntimeException e) {
                LOG.errorf(e, "No se pudo enviar el aviso de deudas del local %d", local);
            }
        }
    }

    /** Envía ya el aviso a cada socio activo que debe dinero, sin contar cuotas de meses que aún no han empezado. */
    private ResultadoEnvio enviarAhora(Integer localId, LocalDate hoy) {
        String nombreLocal = QuarkusTransaction.requiringNew().call(() -> (String) em.createNativeQuery(
                "SELECT nombre FROM locales WHERE id = :l").setParameter("l", localId).getSingleResult());
        List<Deudor> deudores = QuarkusTransaction.requiringNew().call(() -> tesoreria.socios(localId, null).stream()
            .filter(s -> Boolean.TRUE.equals(s.activo()) && s.saldo().signum() > 0)
            .map(s -> new Deudor(s.usuarioId(), s.nombre(),
                s.saldo().subtract(cuotasAdelantadas(localId, s.usuarioId(), hoy)), emailDe(s.usuarioId())))
            .filter(d -> d.saldo().signum() > 0 && d.email().isPresent())
            .toList());
        int enviados = 0;
        int fallidos = 0;
        for (Deudor d : deudores) {
            try {
                enviar(d, nombreLocal);
                notificaciones.deuda(d.usuarioId(), d.saldo());
                enviados++;
            } catch (EmailException e) {
                fallidos++;
                LOG.errorf(e, "No se pudo enviar el aviso de deuda al socio %d", d.usuarioId());
            }
        }
        return new ResultadoEnvio(enviados, fallidos);
    }

    /** Envío a mano: además de enviarlo, cuenta como el aviso de este mes si aún no había salido. */
    public ResultadoEnvio enviarAMano(Integer localId, LocalDate hoy) {
        ResultadoEnvio r = enviarAhora(localId, hoy);
        String periodo = YearMonth.from(hoy).toString();
        if (r.enviados() > 0 && !yaEnviado(localId, periodo)) {
            registrar(localId, periodo, r);
        }
        return r;
    }

    private record Deudor(Integer usuarioId, String nombre, BigDecimal saldo, Optional<String> email) {
    }

    private Optional<String> emailDe(Integer usuarioId) {
        return Optional.ofNullable((String) em.createNativeQuery("SELECT email FROM usuarios WHERE id = :u")
            .setParameter("u", usuarioId).getSingleResult()).filter(e -> !e.isBlank());
    }

    /** Cuotas ya cargadas de meses posteriores al actual: se ven en su cuenta, pero todavía no se reclaman. */
    private BigDecimal cuotasAdelantadas(Integer localId, Integer usuarioId, LocalDate hoy) {
        return (BigDecimal) em.createNativeQuery("SELECT COALESCE(SUM(importe), 0) FROM movimientos WHERE local_id = :l "
                + "AND usuario_id = :u AND origen = :o AND origen_ref > :mes AND NOT anulado")
            .setParameter("l", localId).setParameter("u", usuarioId).setParameter("o", Movimiento.ORIGEN_CUOTA)
            .setParameter("mes", YearMonth.from(hoy).toString()).getSingleResult();
    }

    private boolean yaEnviado(Integer localId, String periodo) {
        return QuarkusTransaction.requiringNew().call(() -> !em.createNativeQuery(
                "SELECT 1 FROM avisos_enviados WHERE local_id = :l AND tipo = :t AND periodo = :p")
            .setParameter("l", localId).setParameter("t", TIPO).setParameter("p", periodo)
            .getResultList().isEmpty());
    }

    private void registrar(Integer localId, String periodo, ResultadoEnvio r) {
        QuarkusTransaction.requiringNew().run(() -> em.createNativeQuery(
                "INSERT INTO avisos_enviados (local_id, tipo, periodo, enviados, fallidos) VALUES (:l, :t, :p, :e, :f) "
                    + "ON CONFLICT (local_id, tipo, periodo) DO NOTHING")
            .setParameter("l", localId).setParameter("t", TIPO).setParameter("p", periodo)
            .setParameter("e", r.enviados()).setParameter("f", r.fallidos())
            .executeUpdate());
    }

    private void enviar(Deudor d, String local) {
        String importe = NumberFormat.getCurrencyInstance(ES).format(d.saldo());
        String app = frontendBaseUrl.replaceAll("/+$", "") + "/pagos";
        email.enviar(d.email().orElseThrow(), "Tienes " + importe + " pendientes en " + local,
            "<p>Hola " + escapar(d.nombre()) + ",</p>"
                + "<p>Según la tesorería de " + escapar(local) + ", tienes pendientes <strong>" + importe
                + "</strong>.</p>"
                + "<p>Puedes ver el detalle de tus cuotas y cargos en la app, en Pagos.</p>"
                + "<p><a href=\"" + app + "\">Ver mis pagos</a></p>"
                + "<p>Si ya lo has pagado, avisa a tesorería para que lo apunte. ¡Gracias!</p>",
            "Hola " + d.nombre() + ",\n\nSegún la tesorería de " + local + ", tienes pendientes " + importe + ".\n"
                + "Puedes ver el detalle de tus cuotas y cargos en la app, en Pagos: " + app + "\n\n"
                + "Si ya lo has pagado, avisa a tesorería para que lo apunte. ¡Gracias!");
    }

    private static LocalDateTime instante(Object valor) {
        return valor instanceof java.sql.Timestamp t ? t.toLocalDateTime() : (LocalDateTime) valor;
    }
}
