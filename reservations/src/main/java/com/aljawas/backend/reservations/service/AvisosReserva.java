package com.aljawas.backend.reservations.service;

import com.aljawas.backend.mail.EmailService;
import com.aljawas.backend.notificaciones.Notificacion;
import com.aljawas.backend.notificaciones.TipoNotificacion;
import com.aljawas.backend.notificaciones.service.NotificacionesService;
import com.aljawas.backend.reservations.model.ReservaDay;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

import static com.aljawas.backend.auth.annotation.Permisos.RESERVATIONS_APROBAR;

/**
 * Emails y notificaciones push de la aprobación de reservas de día: a quien aprueba, cuando llega una reserva pendiente; al socio, cuando
 * se aprueba o se rechaza. Se envían en segundo plano y un fallo del correo no afecta a la reserva (solo se registra).
 * Los datos se leen antes, en el hilo de la petición.
 */
@ApplicationScoped
public class AvisosReserva {

    private static final Locale ES = Locale.forLanguageTag("es-ES");
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", ES);
    private static final Logger LOG = Logger.getLogger(AvisosReserva.class);

    @Inject
    EntityManager em;

    @Inject
    EmailService email;

    @Inject
    NotificacionesService notificaciones;

    @ConfigProperty(name = "aljawas.frontend.base-url", defaultValue = "http://localhost:4321")
    String frontendBaseUrl;

    /** Reserva nueva pendiente: aviso a quien puede aprobarla (menos a quien reserva). */
    public void pendiente(ReservaDay r) {
        Persona socio = persona(r.getUsuarioId());
        String local = nombreLocal(r.getLocalId());
        String dia = FECHA.format(r.getFechaReserva());
        String nota = r.getDescripcion() == null ? "" : r.getDescripcion();
        String app = app();
        notificaciones.aLocal(r.getLocalId(), TipoNotificacion.RESERVAS_POR_APROBAR, r.getUsuarioId(), new Notificacion(
            "Reserva por aprobar", socio.nombre() + ", " + dia + (nota.isEmpty() ? "" : " («" + nota + "»)"), "/reservas",
            etiqueta(r)));
        for (Persona a : aprobadores(r.getLocalId())) {
            if (a.id().equals(r.getUsuarioId())) {
                continue;
            }
            enSegundoPlano(a.email(), "Reserva por aprobar: " + dia,
                "<p>Hola " + escapar(a.nombre()) + ",</p>"
                    + "<p><b>" + escapar(socio.nombre()) + "</b> ha reservado " + escapar(local) + " el <b>" + dia + "</b>"
                    + (nota.isEmpty() ? "" : " («" + escapar(nota) + "»)") + ".</p>"
                    + "<p>El día queda apartado hasta que se apruebe o se rechace.</p>"
                    + "<p><a href=\"" + app + "/\">Aprobar o rechazar en Aljawas</a></p>",
                "Hola " + a.nombre() + ",\n\n" + socio.nombre() + " ha reservado " + local + " el " + dia
                    + (nota.isEmpty() ? "" : " («" + nota + "»)") + ".\n\n"
                    + "El día queda apartado hasta que se apruebe o se rechace.\n\nAprobar o rechazar en Aljawas: " + app + "/");
        }
    }

    public void aprobada(ReservaDay r) {
        Persona socio = persona(r.getUsuarioId());
        String dia = FECHA.format(r.getFechaReserva());
        String local = nombreLocal(r.getLocalId());
        alSocio(r, "Reserva aprobada", "El " + dia + " es tuyo. ¡Que lo disfrutes!");
        enSegundoPlano(socio.email(), "Reserva aprobada: " + dia,
            "<p>Hola " + escapar(socio.nombre()) + ",</p><p>Tu reserva de " + escapar(local) + " el <b>" + dia
                + "</b> está aprobada. ¡Que lo disfrutes!</p><p><a href=\"" + app() + "/reservas\">Ver en Aljawas</a></p>",
            "Hola " + socio.nombre() + ",\n\nTu reserva de " + local + " el " + dia + " está aprobada. ¡Que lo disfrutes!\n\n"
                + app() + "/reservas");
    }

    public void rechazada(ReservaDay r) {
        Persona socio = persona(r.getUsuarioId());
        String dia = FECHA.format(r.getFechaReserva());
        String local = nombreLocal(r.getLocalId());
        String motivo = r.getMotivoCancelacion();
        alSocio(r, "Reserva no aprobada", "El " + dia + " queda libre. Motivo: " + motivo);
        enSegundoPlano(socio.email(), "Reserva no aprobada: " + dia,
            "<p>Hola " + escapar(socio.nombre()) + ",</p><p>Tu reserva de " + escapar(local) + " el <b>" + dia
                + "</b> no se ha aprobado y el día queda libre.</p><p>Motivo: " + escapar(motivo) + "</p>"
                + "<p>Si tienes dudas, habla con la junta.</p><p><a href=\"" + app() + "/reservas\">Ver en Aljawas</a></p>",
            "Hola " + socio.nombre() + ",\n\nTu reserva de " + local + " el " + dia
                + " no se ha aprobado y el día queda libre.\n\nMotivo: " + motivo + "\n\nSi tienes dudas, habla con la junta.\n\n"
                + app() + "/reservas");
    }

    /** Otra persona le ha cancelado la reserva. Solo notificación: de esto no se manda email. */
    public void cancelada(ReservaDay r) {
        alSocio(r, "Reserva cancelada", "Se ha cancelado tu reserva del " + FECHA.format(r.getFechaReserva()) + ".");
    }

    private void alSocio(ReservaDay r, String titulo, String texto) {
        notificaciones.aUsuario(r.getUsuarioId(), TipoNotificacion.RESERVAS, new Notificacion(titulo, texto, "/reservas", etiqueta(r)));
    }

    private static String etiqueta(ReservaDay r) {
        return "reserva-" + r.getId();
    }

    private record Persona(Integer id, String nombre, String email) {
    }

    @SuppressWarnings("unchecked")
    private List<Persona> aprobadores(Integer localId) {
        List<Object[]> filas = em.createNativeQuery("""
                SELECT DISTINCT u.id, u.nombre, u.email
                FROM usuarios u
                JOIN perfiles_roles pr ON pr.perfil_id = u.perfil_id
                JOIN roles r ON r.id = pr.rol_id AND r.activo = true
                JOIN roles_permisos rp ON rp.rol_id = r.id
                JOIN permisos p ON p.id = rp.permiso_id AND p.codigo = :permiso
                WHERE u.local_id = :local AND u.activo = true AND u.email IS NOT NULL
                  AND NOT COALESCE(u.es_god, false)""")
            .setParameter("permiso", RESERVATIONS_APROBAR)
            .setParameter("local", localId)
            .getResultList();
        return filas.stream().map(f -> new Persona(((Number) f[0]).intValue(), (String) f[1], (String) f[2])).toList();
    }

    private Persona persona(Integer usuarioId) {
        Object[] f = (Object[]) em.createNativeQuery("SELECT id, nombre, email FROM usuarios WHERE id = :id")
            .setParameter("id", usuarioId).getSingleResult();
        return new Persona(((Number) f[0]).intValue(), (String) f[1], (String) f[2]);
    }

    private String nombreLocal(Integer localId) {
        return (String) em.createNativeQuery("SELECT nombre FROM locales WHERE id = :id")
            .setParameter("id", localId).getSingleResult();
    }

    private String app() {
        return frontendBaseUrl.replaceAll("/+$", "");
    }

    private void enSegundoPlano(String destinatario, String asunto, String html, String texto) {
        if (destinatario == null || destinatario.isBlank()) {
            return;
        }
        Thread.ofVirtual().name("aviso-reserva").start(() -> {
            try {
                email.enviar(destinatario, asunto, html, texto);
            } catch (RuntimeException e) {
                LOG.errorf(e, "No se pudo enviar el aviso de reserva (%s)", asunto);
            }
        });
    }

    private static String escapar(String texto) {
        return texto == null ? "" : texto.replace("&", "&amp;").replace("<", "&lt;")
            .replace(">", "&gt;").replace("\"", "&quot;");
    }

}
