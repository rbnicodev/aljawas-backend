package com.aljawas.backend.mesas.service;

import com.aljawas.backend.mesas.logic.ReglasMesa;
import com.aljawas.backend.mesas.model.ProgramaMesa;
import com.aljawas.backend.mesas.model.TurnoMesa;
import com.aljawas.backend.notificaciones.Notificacion;
import com.aljawas.backend.notificaciones.TipoNotificacion;
import com.aljawas.backend.notificaciones.service.NotificacionesService;
import com.aljawas.backend.shared.ajustes.Ajuste;
import com.aljawas.backend.shared.ajustes.Ajustes;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.scheduler.Scheduled;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import org.jboss.logging.Logger;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Notificaciones push de las mesas: últimas horas para apuntarse (a quien no lo ha hecho) y cambios en un turno (a
 * quien tenía mesa). No hay emails de esto.
 */
@ApplicationScoped
public class AvisosMesas {

    private static final Logger LOG = Logger.getLogger(AvisosMesas.class);
    private static final Locale ES = Locale.of("es", "ES");
    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", ES);
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");
    /** Los turnos cuyo aviso saldría en este rato van juntos en el primero. */
    private static final int HORAS_AGRUPAR = 12;

    @Inject
    EntityManager em;

    @Inject
    ParametrosMesaService parametros;

    @Inject
    Ajustes ajustes;

    @Inject
    NotificacionesService notificaciones;

    // ========== CAMBIOS ==========

    /** Le han quitado la mesa (también al anular un turno, que obliga a borrar antes sus reservas). */
    public void reservaAnulada(Integer usuarioId, TurnoMesa turno) {
        notificaciones.aUsuario(usuarioId, TipoNotificacion.MESAS, new Notificacion("Mesa anulada",
            "Se ha anulado tu mesa de " + turno.getNombre() + ", " + cuando(turno.inicio()) + ".", "/mesas",
            "turno-" + turno.getId()));
    }

    public void turnoMovido(TurnoMesa turno, Integer autorId) {
        Notificacion n = new Notificacion("Cambia el día o la hora",
            turno.getNombre() + " pasa al " + cuando(turno.inicio()) + ". Tu mesa se mantiene.",
            "/mesas/turno/" + turno.getId(), "turno-" + turno.getId());
        avisar(conMesa("r.turnoId = :id", turno.getId()), autorId, n);
    }

    /** Se mueve el programa entero: un solo aviso aunque se tenga mesa en varios turnos. */
    public void programaMovido(ProgramaMesa programa, Integer autorId) {
        Notificacion n = new Notificacion("Cambian las fechas",
            programa.getNombre() + " empieza ahora el " + DIA.format(programa.getFechaInicio()) + ". Revisa tus mesas.",
            "/mesas", "programa-" + programa.getId());
        avisar(conMesa("r.turnoId IN (SELECT t.id FROM TurnoMesa t WHERE t.programaId = :id)", programa.getId()), autorId, n);
    }

    private List<Integer> conMesa(String condicion, Integer id) {
        return em.createQuery("SELECT DISTINCT r.usuarioId FROM ReservaMesa r WHERE " + condicion, Integer.class)
            .setParameter("id", id).getResultList();
    }

    private void avisar(List<Integer> usuarios, Integer menos, Notificacion n) {
        usuarios.stream().filter(u -> !u.equals(menos)).forEach(u -> notificaciones.aUsuario(u, TipoNotificacion.MESAS, n));
    }

    // ========== ÚLTIMAS HORAS PARA APUNTARSE ==========

    @Scheduled(cron = "{aljawas.mesas.cron-aviso-plazo:0 25 * * * ?}", identity = "aviso-plazo-mesas")
    void programado() {
        if (ajustes.activo(Ajuste.AVISOS_ACTIVOS) && notificaciones.disponibles()) {
            avisarPlazos(LocalDateTime.now());
        }
    }

    /** Avisa en cada local de los turnos que están a punto de cerrar. Un local que falle no frena a los demás. */
    public void avisarPlazos(LocalDateTime ahora) {
        if (!ReglasMesa.horaDeAvisar(ahora)) {
            return;
        }
        List<Integer> locales = QuarkusTransaction.requiringNew().call(() -> em.createQuery("SELECT DISTINCT t.localId FROM TurnoMesa t, "
                + "Local l WHERE l.id = t.localId AND l.activo = true AND t.fecha >= :hoy AND t.avisoPlazoEn IS NULL", Integer.class)
            .setParameter("hoy", ahora.toLocalDate()).getResultList());
        for (Integer local : locales) {
            try {
                List<PorCerrar> turnos = QuarkusTransaction.requiringNew().call(() -> marcar(local, ahora));
                if (!turnos.isEmpty()) {
                    invitar(local, turnos, ahora);
                }
            } catch (RuntimeException e) {
                LOG.errorf(e, "No se ha podido avisar de los plazos de mesas del local %d", local);
            }
        }
    }

    /** @param conMesa quienes ya se han apuntado */
    private record PorCerrar(Integer id, String nombre, LocalDateTime limite, Set<Integer> conMesa) {
    }

    /** Los turnos de los que hay que avisar ya, marcados como avisados. Sin platos o llenos no se puede reservar: esperan. */
    private List<PorCerrar> marcar(Integer local, LocalDateTime ahora) {
        int horasLocal = parametros.entero(local, ParametrosMesaService.HORAS_LIMITE_EDICION);
        int aforo = parametros.entero(local, ParametrosMesaService.AFORO_ADULTOS);
        Map<TurnoMesa, LocalDateTime> limites = new HashMap<>();
        List<TurnoMesa> abiertos = em.createQuery("SELECT t FROM TurnoMesa t WHERE t.localId = :l AND t.fecha >= :hoy "
                + "AND t.avisoPlazoEn IS NULL ORDER BY t.fecha, t.horaInicio", TurnoMesa.class)
            .setParameter("l", local).setParameter("hoy", ahora.toLocalDate()).getResultList().stream()
            .filter(t -> {
                limites.put(t, t.inicio().minusHours(t.getHorasLimiteEdicion() != null ? t.getHorasLimiteEdicion() : horasLocal));
                return ahora.isBefore(limites.get(t)) && conPlatos(t.getId()) && ReglasMesa.cabeEnAforo(ocupados(t.getId()), 1, aforo);
            }).toList();
        if (abiertos.stream().allMatch(t -> ahora.isBefore(ReglasMesa.momentoDeAvisar(limites.get(t))))) {
            return List.of();
        }
        return abiertos.stream()
            .filter(t -> !ahora.plusHours(HORAS_AGRUPAR).isBefore(ReglasMesa.momentoDeAvisar(limites.get(t))))
            .map(t -> {
                t.setAvisoPlazoEn(ahora);
                return new PorCerrar(t.getId(), t.getNombre(), limites.get(t), new HashSet<>(conMesa("r.turnoId = :id", t.getId())));
            }).toList();
    }

    private void invitar(Integer local, List<PorCerrar> turnos, LocalDateTime ahora) {
        Set<Integer> conAlguna = turnos.stream().flatMap(t -> t.conMesa().stream()).collect(Collectors.toSet());
        notificaciones.aLocal(local, TipoNotificacion.MESAS, conAlguna, invitacion(turnos, ahora));
        // A quien ya tiene mesa en alguno, solo los que le faltan
        for (Integer usuario : conAlguna) {
            List<PorCerrar> faltan = new ArrayList<>(turnos);
            faltan.removeIf(t -> t.conMesa().contains(usuario));
            if (!faltan.isEmpty()) {
                notificaciones.aUsuario(usuario, TipoNotificacion.MESAS, invitacion(faltan, ahora));
            }
        }
    }

    private static Notificacion invitacion(List<PorCerrar> turnos, LocalDateTime ahora) {
        String etiqueta = "plazo-" + turnos.get(0).id();
        if (turnos.size() == 1) {
            PorCerrar t = turnos.get(0);
            return new Notificacion("Últimas horas para apuntarte", t.nombre() + ": puedes reservar hasta "
                + plazo(t.limite(), ahora.toLocalDate()) + ".", "/mesas/turno/" + t.id(), etiqueta);
        }
        return new Notificacion("Últimas horas para apuntarte", turnos.stream()
            .map(t -> t.nombre() + " (hasta " + plazo(t.limite(), ahora.toLocalDate()) + ")")
            .collect(Collectors.joining(", ")) + ".", "/mesas", etiqueta);
    }

    private static String plazo(LocalDateTime limite, LocalDate hoy) {
        LocalDate dia = limite.toLocalDate();
        String cuando = dia.equals(hoy) ? "hoy" : dia.equals(hoy.plusDays(1)) ? "mañana" : "el " + DIA.format(dia);
        return cuando + " a las " + HORA.format(limite);
    }

    private static String cuando(LocalDateTime inicio) {
        return DIA.format(inicio) + " a las " + HORA.format(inicio);
    }

    private boolean conPlatos(Integer turnoId) {
        return em.createQuery("SELECT COUNT(p) FROM PlatoMesa p, MenuMesa m WHERE p.menuId = m.id AND m.turnoId = :t "
            + "AND p.disponible = true", Long.class).setParameter("t", turnoId).getSingleResult() > 0;
    }

    private int ocupados(Integer turnoId) {
        return em.createQuery("SELECT COALESCE(SUM(r.comensales), 0) FROM ReservaMesa r WHERE r.turnoId = :t", Long.class)
            .setParameter("t", turnoId).getSingleResult().intValue();
    }
}
