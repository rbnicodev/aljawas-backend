package com.aljawas.backend.reservations.service;

import com.aljawas.backend.shared.ajustes.Ajuste;
import com.aljawas.backend.shared.ajustes.Ajustes;
import com.aljawas.backend.mail.EmailException;
import com.aljawas.backend.mail.EmailService;
import com.aljawas.backend.notificaciones.Notificacion;
import com.aljawas.backend.notificaciones.TipoNotificacion;
import com.aljawas.backend.notificaciones.service.NotificacionesService;
import com.aljawas.backend.mail.ResultadoEnvio;
import com.aljawas.backend.parametros.service.ParametrosService;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.scheduler.Scheduled;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;
import java.util.Locale;

/**
 * Tras una reserva de día, envía a quien reservó un email recordando dejar el local limpio, recogido y con las
 * existencias repuestas. Cada local decide cuántos días después del día reservado (norma
 * {@value #CLAVE}; 0 = el mismo día, negativo = desactivado). Cada reserva recibe un único recordatorio; si el servidor
 * estuvo parado o falló el correo, se reintenta durante {@value #MARGEN_DIAS} días más y después se da por perdido.
 */
@ApplicationScoped
public class RecordatoriosLimpieza {

    public static final String CLAVE = "reservas.dias_recordatorio_limpieza";
    static final int MARGEN_DIAS = 2;
    /** Más que el máximo que ofrece la pantalla de normas: solo acota la consulta. */
    private static final int DIAS_MAXIMOS = 60;
    static final int DIAS_A_MANO = 7;
    private static final Locale ES = Locale.forLanguageTag("es-ES");
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", ES);
    private static final Logger LOG = Logger.getLogger(RecordatoriosLimpieza.class);

    @Inject
    EntityManager em;

    @Inject
    ParametrosService parametros;

    @Inject
    Ajustes ajustes;

    @Inject
    EmailService email;

    @Inject
    NotificacionesService notificaciones;

    @ConfigProperty(name = "aljawas.frontend.base-url", defaultValue = "http://localhost:4321")
    String frontendBaseUrl;

    /** Se comprueba cada hora: la hora de envío la fija el god ({@link Ajuste#AVISOS_HORA}). */
    @Scheduled(cron = "{aljawas.reservas.cron-recordatorio-limpieza:0 0 * * * ?}", identity = "recordatorio-limpieza")
    void programado() {
        if (!ajustes.activo(Ajuste.AVISOS_ACTIVOS) || LocalTime.now().getHour() != ajustes.entero(Ajuste.AVISOS_HORA)) {
            return;
        }
        int enviados = enviarPendientes(LocalDate.now());
        if (enviados > 0) {
            LOG.infof("Recordatorios de limpieza enviados: %d", enviados);
        }
    }

    /** Envía los recordatorios que tocan hoy (o que se retrasaron como mucho {@value #MARGEN_DIAS} días). */
    public int enviarPendientes(LocalDate hoy) {
        return recorrer(null, hoy.minusDays(DIAS_MAXIMOS + MARGEN_DIAS), hoy, hoy, true).enviados();
    }

    /**
     * Envío a mano desde la gestión de reservas: avisa ya a quien tuvo el local en los últimos {@value #DIAS_A_MANO}
     * días (hoy incluido) y aún no recibió el recordatorio, sea cual sea la norma del local.
     */
    public ResultadoEnvio enviarAhora(Integer localId, LocalDate hoy) {
        return recorrer(localId, hoy.minusDays(DIAS_A_MANO - 1), hoy, hoy, false);
    }

    private ResultadoEnvio recorrer(Integer soloLocal, LocalDate desde, LocalDate hasta, LocalDate hoy, boolean segunNorma) {
        List<?> filas = QuarkusTransaction.requiringNew().call(() -> {
            var consulta = em.createNativeQuery("""
                    SELECT r.id, r.local_id, r.fecha_reserva, u.nombre, u.email, l.nombre, u.id
                    FROM reservas_day r
                    JOIN usuarios u ON u.id = r.usuario_id
                    JOIN locales l ON l.id = r.local_id
                    WHERE r.cancelada = false AND r.recordatorio_enviado_en IS NULL AND u.activo = true AND l.activo = true
                      AND r.fecha_reserva BETWEEN :desde AND :hasta""" + (soloLocal == null ? "" : " AND r.local_id = :local")
                    + " ORDER BY r.fecha_reserva, r.id")
                .setParameter("desde", desde)
                .setParameter("hasta", hasta);
            if (soloLocal != null) {
                consulta.setParameter("local", soloLocal);
            }
            return consulta.getResultList();
        });

        int enviados = 0;
        int fallidos = 0;
        for (Object fila : filas) {
            Object[] f = (Object[]) fila;
            int reserva = ((Number) f[0]).intValue();
            int local = ((Number) f[1]).intValue();
            LocalDate dia = fecha(f[2]);
            if (segunNorma) {
                int dias = parametros.entero(local, CLAVE).orElse(1);
                LocalDate cuando = dia.plusDays(Math.max(dias, 0));
                if (dias < 0 || cuando.isAfter(hoy) || cuando.isBefore(hoy.minusDays(MARGEN_DIAS))) {
                    continue;
                }
            }
            try {
                int socio = ((Number) f[6]).intValue();
                List<String> sinReponer = sinReponer(socio);
                enviar((String) f[4], (String) f[3], (String) f[5], dia, hoy, sinReponer);
                notificaciones.aUsuario(socio, TipoNotificacion.RESERVAS, new Notificacion("Recuerda dejar el local listo",
                    "Limpio, recogido y con las existencias repuestas."
                        + (sinReponer.isEmpty() ? "" : " Te falta reponer " + String.join(", ", sinReponer) + "."),
                    sinReponer.isEmpty() ? "/reservas" : "/existencias", "limpieza-" + reserva));
                QuarkusTransaction.requiringNew().run(() -> em.createNativeQuery(
                        "UPDATE reservas_day SET recordatorio_enviado_en = CURRENT_TIMESTAMP WHERE id = :id")
                    .setParameter("id", reserva).executeUpdate());
                enviados++;
            } catch (EmailException e) {
                fallidos++;
                LOG.errorf(e, "No se pudo enviar el recordatorio de limpieza de la reserva %d", reserva);
            }
        }
        return new ResultadoEnvio(enviados, fallidos);
    }

    /** Lo que el socio gastó del inventario y aún no ha repuesto, p. ej. «2 × Botella de ron (20,00 €)». */
    private List<String> sinReponer(int usuarioId) {
        List<?> filas = QuarkusTransaction.requiringNew().call(() -> em.createNativeQuery("""
                SELECT p.nombre, sum(m.pendiente), sum(m.pendiente * m.precio_unitario)
                FROM movimientos_inventario m JOIN productos_inventario p ON p.id = m.producto_id
                WHERE m.usuario_id = :u AND m.tipo = 'CONSUMO' AND m.anulado = false AND m.pendiente > 0
                GROUP BY p.nombre ORDER BY p.nombre""")
            .setParameter("u", usuarioId).getResultList());
        return filas.stream().map(fila -> {
            Object[] f = (Object[]) fila;
            return ((Number) f[1]).intValue() + " × " + f[0] + " (" + java.text.NumberFormat.getCurrencyInstance(ES).format(f[2]) + ")";
        }).toList();
    }

    private void enviar(String destinatario, String nombre, String local, LocalDate dia, LocalDate hoy,
                        List<String> sinReponer) {
        String cuando = dia.equals(hoy)
            ? "Hoy tienes reservado " + local + "."
            : "El " + FECHA.format(dia) + " tuviste reservado " + local + ".";
        String deber = dia.equals(hoy) ? "Recuerda que al terminar el local tiene que quedar:"
            : "Te recordamos que el local tiene que quedar:";
        String app = frontendBaseUrl.replaceAll("/+$", "");
        email.enviar(destinatario, "Recuerda dejar el local listo",
            "<p>Hola " + escapar(nombre) + ",</p>"
                + "<p>" + escapar(cuando) + " " + deber + "</p>"
                + "<ul><li>Limpio</li><li>Recogido</li><li>Con las existencias repuestas</li></ul>"
                + (sinReponer.isEmpty() ? "" : "<p>Según lo que apuntaste, tienes sin reponer:</p><ul>"
                    + sinReponer.stream().map(s -> "<li>" + escapar(s) + "</li>").collect(Collectors.joining())
                    + "</ul><p>Si lo repones, apúntalo en Existencias y se te quita de tu cuenta.</p>")
                + "<p>Así lo encuentra bien el siguiente socio. ¡Gracias por cuidarlo entre todos!</p>"
                + "<p><a href=\"" + app + "\">Abrir Aljawas</a></p>",
            "Hola " + nombre + ",\n\n" + cuando + " " + deber + "\n"
                + "- Limpio\n- Recogido\n- Con las existencias repuestas\n\n"
                + (sinReponer.isEmpty() ? "" : "Según lo que apuntaste, tienes sin reponer:\n"
                    + sinReponer.stream().map(s -> "- " + s + "\n").collect(Collectors.joining())
                    + "Si lo repones, apúntalo en Existencias y se te quita de tu cuenta.\n\n")
                + "Así lo encuentra bien el siguiente socio. ¡Gracias por cuidarlo entre todos!\n" + app);
    }

    private static LocalDate fecha(Object valor) {
        return valor instanceof java.sql.Date d ? d.toLocalDate() : (LocalDate) valor;
    }

    private static String escapar(String texto) {
        return texto == null ? "" : texto.replace("&", "&amp;").replace("<", "&lt;")
            .replace(">", "&gt;").replace("\"", "&quot;");
    }
}
