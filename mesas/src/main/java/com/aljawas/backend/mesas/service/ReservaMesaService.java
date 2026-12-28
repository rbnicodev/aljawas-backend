package com.aljawas.backend.mesas.service;

import com.aljawas.backend.auth.filter.JwtSecurityContext.JwtPrincipal;
import com.aljawas.backend.mesas.dto.ComensalMesaRequest;
import com.aljawas.backend.mesas.dto.ComensalMesaResponse;
import com.aljawas.backend.mesas.dto.DisponibilidadTurnoResponse;
import com.aljawas.backend.mesas.dto.ReservaMesaRequest;
import com.aljawas.backend.mesas.dto.ReservaMesaResponse;
import com.aljawas.backend.mesas.dto.TurnoProximoResponse;
import com.aljawas.backend.mesas.logic.ReglasMesa;
import com.aljawas.backend.mesas.model.MenuMesa;
import com.aljawas.backend.mesas.model.PlatoMesa;
import com.aljawas.backend.mesas.model.ReservaMesa;
import com.aljawas.backend.mesas.model.ReservaMesaComensal;
import com.aljawas.backend.mesas.model.TurnoMesa;
import com.aljawas.backend.payments.model.CategoriaContable;
import com.aljawas.backend.payments.model.Movimiento;
import com.aljawas.backend.payments.service.CargosAutomaticosService;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.core.Response;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Reservas de mesa por turno. El turno se bloquea (PESSIMISTIC_WRITE) en cada mutación para que el aforo
 * no pueda sobrepasarse con reservas concurrentes. Cada reserva con importe genera un cargo de menús en la cuenta
 * del socio (tesorería), que se ajusta al modificarla y se anula al borrarla.
 */
@ApplicationScoped
public class ReservaMesaService {

    public static final String PERMISO_GESTIONAR = com.aljawas.backend.auth.annotation.Permisos.MESAS_GESTIONAR;

    @PersistenceContext
    private EntityManager em;


    @Inject
    ParametrosMesaService parametros;

    @Inject
    CargosAutomaticosService cargos;

    @Transactional
    public ReservaMesaResponse crear(JwtPrincipal principal, Integer turnoId, ReservaMesaRequest req) {
        TurnoMesa turno = bloquearTurno(turnoId);
        verificarLocal(principal, turno.getLocalId());
        boolean gestor = principal.tienePermiso(PERMISO_GESTIONAR);
        Integer usuarioId = req != null && req.usuarioId() != null ? req.usuarioId() : principal.getUserId();
        boolean paraOtro = !usuarioId.equals(principal.getUserId());
        if (paraOtro) {
            if (!gestor) {
                throw new MesasException(Response.Status.FORBIDDEN, "RESERVA_NO_PROPIA",
                    "Solo el cuartelero puede reservar en nombre de otro socio");
            }
            boolean delLocal = !em.createQuery(
                    "SELECT u.id FROM Usuario u WHERE u.id = :id AND u.localId = :local AND u.activo = true")
                .setParameter("id", usuarioId).setParameter("local", turno.getLocalId())
                .getResultList().isEmpty();
            if (!delLocal) {
                throw new MesasException(Response.Status.NOT_FOUND, "NO_ENCONTRADO", "Usuario no encontrado");
            }
        }
        if (!gestor) {
            if (!ReglasMesa.dentroDePlazo(LocalDateTime.now(), turno.inicio(), 0)) {
                throw new MesasException(Response.Status.CONFLICT, "TURNO_INICIADO", "El turno ya ha comenzado");
            }
            // Pasado el límite de edición no entran reservas nuevas: el cuartelero ya cuenta con las que hay
            if (modoPara(turno) == ReglasMesa.ModoEdicion.CERRADA) {
                throw new MesasException(Response.Status.CONFLICT, "FUERA_DE_PLAZO",
                    "Las reservas para este turno están cerradas");
            }
        }
        boolean yaReservo = em.createQuery(
                "SELECT COUNT(r) FROM ReservaMesa r WHERE r.turnoId = :turnoId AND r.usuarioId = :usuarioId", Long.class)
            .setParameter("turnoId", turnoId)
            .setParameter("usuarioId", usuarioId)
            .getSingleResult() > 0;
        if (yaReservo) {
            throw new MesasException(Response.Status.CONFLICT, "RESERVA_EXISTENTE",
                paraOtro ? "Ese socio ya tiene una reserva para este turno" : "Ya tienes una reserva para este turno");
        }

        Calculo calculo = calcular(turno, req, 0);
        ReservaMesa reserva = new ReservaMesa();
        reserva.setLocalId(turno.getLocalId());
        reserva.setTurnoId(turnoId);
        reserva.setUsuarioId(usuarioId);
        aplicar(reserva, calculo);
        em.persist(reserva);
        em.flush();
        guardarComensales(reserva.getId(), req.comensales());
        sincronizarCargo(reserva, turno);
        return respuesta(reserva);
    }

    @Transactional
    public ReservaMesaResponse actualizar(JwtPrincipal principal, Integer reservaId, ReservaMesaRequest req) {
        // Siempre primero el turno y luego la reserva, para no cruzarse con recalcular
        TurnoMesa turno = bloquearTurnoDeReserva(reservaId);
        ReservaMesa reserva = bloquearReserva(reservaId);
        verificarLocal(principal, reserva.getLocalId());
        boolean gestor = principal.tienePermiso(PERMISO_GESTIONAR);
        ReglasMesa.ModoEdicion modo = verificarAcceso(principal, reserva, turno, gestor, false);

        Calculo calculo = calcular(turno, req, reserva.getId());
        if (modo == ReglasMesa.ModoEdicion.SOLO_AUMENTAR
                && (calculo.adultos() < reserva.getComensales() || calculo.ninos() < reserva.getNinos())) {
            throw new MesasException(Response.Status.CONFLICT, "NO_REDUCIR_COMENSALES",
                "Ya no se pueden quitar comensales; solo añadir");
        }
        em.createQuery("DELETE FROM ReservaMesaComensal c WHERE c.reservaId = :reservaId")
            .setParameter("reservaId", reserva.getId())
            .executeUpdate();
        aplicar(reserva, calculo);
        guardarComensales(reserva.getId(), req.comensales());
        sincronizarCargo(reserva, turno);
        return respuesta(reserva);
    }

    @Transactional
    public ReservaEliminada eliminar(JwtPrincipal principal, Integer reservaId) {
        // Siempre primero el turno y luego la reserva, para no cruzarse con recalcular
        TurnoMesa turno = bloquearTurnoDeReserva(reservaId);
        ReservaMesa reserva = bloquearReserva(reservaId);
        verificarLocal(principal, reserva.getLocalId());
        boolean gestor = principal.tienePermiso(PERMISO_GESTIONAR);
        verificarAcceso(principal, reserva, turno, gestor, true);

        em.createQuery("DELETE FROM ReservaMesaComensal c WHERE c.reservaId = :reservaId")
            .setParameter("reservaId", reserva.getId())
            .executeUpdate();
        em.remove(reserva);
        cargos.anular(Movimiento.ORIGEN_MENU, reserva.getId(), "Reserva cancelada");
        return new ReservaEliminada(reserva.getUsuarioId(), turno);
    }

    public record ReservaEliminada(Integer usuarioId, TurnoMesa turno) {
    }

    public List<ReservaMesaResponse> misReservas(JwtPrincipal principal, Integer localId) {
        Integer local = resolverLocal(principal, localId);
        List<ReservaMesa> reservas = em.createQuery(
                "SELECT r FROM ReservaMesa r WHERE r.usuarioId = :usuarioId AND r.localId = :localId ORDER BY r.fechaCreacion DESC",
                ReservaMesa.class)
            .setParameter("usuarioId", principal.getUserId())
            .setParameter("localId", local)
            .getResultList();
        return reservas.stream().map(this::respuesta).toList();
    }

    public List<ReservaMesaResponse> reservasDeTurno(JwtPrincipal principal, Integer turnoId) {
        TurnoMesa turno = turno(turnoId);
        verificarLocal(principal, turno.getLocalId());
        List<ReservaMesa> reservas = em.createQuery(
                "SELECT r FROM ReservaMesa r WHERE r.turnoId = :turnoId ORDER BY r.fechaCreacion", ReservaMesa.class)
            .setParameter("turnoId", turnoId)
            .getResultList();
        return reservas.stream().map(this::respuesta).toList();
    }

    public DisponibilidadTurnoResponse disponibilidad(JwtPrincipal principal, Integer turnoId) {
        TurnoMesa turno = turno(turnoId);
        verificarLocal(principal, turno.getLocalId());
        Integer localId = turno.getLocalId();
        long[] ocupados = ocupacion(turnoId, 0);
        return new DisponibilidadTurnoResponse(
            ocupados[0], parametros.entero(localId, ParametrosMesaService.AFORO_ADULTOS),
            ocupados[1], parametros.entero(localId, ParametrosMesaService.AFORO_NINOS));
    }

    /**
     * Valida la reserva completa (aforo, platos y precio). El aforo excluye la reserva {@code excluirReservaId}
     * para que una edición no se cuente contra sí misma (0 = ninguna).
     */
    private Calculo calcular(TurnoMesa turno, ReservaMesaRequest req, Integer excluirReservaId) {
        if (req == null || req.comensales() == null || req.comensales().isEmpty()) {
            throw new MesasException(Response.Status.BAD_REQUEST, "DATOS_INVALIDOS", "Indica al menos un comensal");
        }
        int ninos = req.ninos() == null ? 0 : req.ninos();
        if (ninos < 0) {
            throw new MesasException(Response.Status.BAD_REQUEST, "DATOS_INVALIDOS", "Los niños no pueden ser negativos");
        }
        int adultos = req.comensales().size();

        Integer localId = turno.getLocalId();
        long[] ocupados = ocupacion(turno.getId(), excluirReservaId);
        if (!ReglasMesa.cabeEnAforo((int) ocupados[0], adultos, parametros.entero(localId, ParametrosMesaService.AFORO_ADULTOS))) {
            throw new MesasException(Response.Status.CONFLICT, "SIN_AFORO", "No hay aforo suficiente para adultos en este turno");
        }
        if (!ReglasMesa.cabeEnAforo((int) ocupados[1], ninos, parametros.entero(localId, ParametrosMesaService.AFORO_NINOS))) {
            throw new MesasException(Response.Status.CONFLICT, "SIN_AFORO", "No hay aforo suficiente para niños en este turno");
        }

        MenuMesa menu = menuDeTurno(turno.getId());
        for (ComensalMesaRequest comensal : req.comensales()) {
            if (comensal == null || comensal.principalId() == null) {
                throw new MesasException(Response.Status.BAD_REQUEST, "PLATO_PRINCIPAL_OBLIGATORIO",
                    "Cada comensal necesita un plato principal");
            }
            validarPlato(menu, comensal.principalId(), "principal");
            if (comensal.entranteId() != null) {
                validarPlato(menu, comensal.entranteId(), "entrante");
            }
            if (comensal.postreId() != null) {
                validarPlato(menu, comensal.postreId(), "postre");
            }
        }

        BigDecimal precio = ReglasMesa.precioReserva(adultos, ninos,
            menu.getPrecioAdulto(), menu.getPrecioNino());
        return new Calculo(adultos, ninos, precio);
    }

    private MenuMesa menuDeTurno(Integer turnoId) {
        List<MenuMesa> menus = em.createQuery("SELECT m FROM MenuMesa m WHERE m.turnoId = :turnoId", MenuMesa.class)
            .setParameter("turnoId", turnoId)
            .getResultList();
        if (menus.isEmpty()) {
            throw new MesasException(Response.Status.NOT_FOUND, "MENU_NO_ENCONTRADO", "El turno no tiene menú");
        }
        return menus.get(0);
    }

    private void validarPlato(MenuMesa menu, Integer platoId, String tipo) {
        PlatoMesa plato = em.find(PlatoMesa.class, platoId);
        if (plato == null || !Objects.equals(plato.getMenuId(), menu.getId())
                || !Boolean.TRUE.equals(plato.getDisponible()) || !tipo.equals(plato.getTipo())) {
            throw new MesasException(Response.Status.BAD_REQUEST, "PLATO_INVALIDO",
                "El plato " + platoId + " no es un " + tipo + " disponible en el menú de este turno");
        }
    }

    private void aplicar(ReservaMesa reserva, Calculo calculo) {
        reserva.setComensales(calculo.adultos());
        reserva.setNinos(calculo.ninos());
        reserva.setPrecioTotal(calculo.precio());
    }

    private void guardarComensales(Integer reservaId, List<ComensalMesaRequest> comensales) {
        int orden = 1;
        for (ComensalMesaRequest c : comensales) {
            em.persist(new ReservaMesaComensal(reservaId, orden++, c.entranteId(), c.principalId(), c.postreId()));
        }
    }

    /**
     * Comprueba quién puede tocar la reserva y en qué momento. Borrar exige plazo LIBRE; editar admite
     * SOLO_AUMENTAR (la validación de no reducir comensales va en {@link #actualizar}). El límite de edición
     * es el del turno si lo tiene, o el global del local.
     */
    private ReglasMesa.ModoEdicion verificarAcceso(JwtPrincipal principal, ReservaMesa reserva, TurnoMesa turno,
                                                  boolean gestor, boolean borrado) {
        boolean propia = Objects.equals(reserva.getUsuarioId(), principal.getUserId());
        if (!propia && !gestor) {
            throw new MesasException(Response.Status.FORBIDDEN, "RESERVA_NO_PROPIA", "Solo puedes modificar tus propias reservas");
        }
        if (gestor) {
            return ReglasMesa.ModoEdicion.LIBRE;
        }
        int horasBorrado = horasBorrado(turno);
        int horasEdicion = horasEdicion(turno);
        ReglasMesa.ModoEdicion modo = modoPara(turno);
        if (borrado && modo != ReglasMesa.ModoEdicion.LIBRE) {
            throw new MesasException(Response.Status.CONFLICT, "FUERA_DE_PLAZO",
                "Fuera del plazo para borrar (" + horasBorrado + " horas antes del turno)");
        }
        if (modo == ReglasMesa.ModoEdicion.CERRADA) {
            throw new MesasException(Response.Status.CONFLICT, "FUERA_DE_PLAZO",
                "Fuera del plazo para modificar (" + horasEdicion + " horas antes del turno)");
        }
        return modo;
    }

    private int horasBorrado(TurnoMesa turno) {
        return parametros.entero(turno.getLocalId(), ParametrosMesaService.HORAS_LIMITE_BORRADO);
    }

    /** Límite de edición del turno si lo tiene, o el global del local. */
    private int horasEdicion(TurnoMesa turno) {
        return turno.getHorasLimiteEdicion() != null
            ? turno.getHorasLimiteEdicion()
            : parametros.entero(turno.getLocalId(), ParametrosMesaService.HORAS_LIMITE_EDICION);
    }

    private ReglasMesa.ModoEdicion modoPara(TurnoMesa turno) {
        return ReglasMesa.modoEdicion(LocalDateTime.now(), turno.inicio(), horasBorrado(turno), horasEdicion(turno));
    }

    /**
     * Turnos del local que aún no han empezado, en orden, con aforo, precios, la reserva del usuario y su plazo.
     */
    public List<TurnoProximoResponse> proximos(JwtPrincipal principal, Integer localId) {
        Integer local = resolverLocal(principal, localId);
        boolean gestor = principal.tienePermiso(PERMISO_GESTIONAR);
        LocalDateTime ahora = LocalDateTime.now();
        List<TurnoMesa> turnos = em.createQuery(
                "SELECT t FROM TurnoMesa t WHERE t.localId = :local AND t.fecha >= :hoy ORDER BY t.fecha, t.horaInicio, t.orden",
                TurnoMesa.class)
            .setParameter("local", local)
            .setParameter("hoy", ahora.toLocalDate())
            .getResultList()
            .stream().filter(t -> t.inicio().isAfter(ahora)).toList();
        if (turnos.isEmpty()) {
            return List.of();
        }
        int aforoAdultos = parametros.entero(local, ParametrosMesaService.AFORO_ADULTOS);
        int aforoNinos = parametros.entero(local, ParametrosMesaService.AFORO_NINOS);
        Map<Integer, String> programas = new HashMap<>();
        em.createQuery("SELECT p.id, p.nombre FROM ProgramaMesa p WHERE p.localId = :local", Object[].class)
            .setParameter("local", local).getResultList()
            .forEach(f -> programas.put((Integer) f[0], (String) f[1]));

        return turnos.stream().map(t -> {
            List<MenuMesa> menus = em.createQuery("SELECT m FROM MenuMesa m WHERE m.turnoId = :t", MenuMesa.class)
                .setParameter("t", t.getId()).getResultList();
            MenuMesa menu = menus.isEmpty() ? null : menus.get(0);
            long platos = menu == null ? 0 : em.createQuery(
                    "SELECT COUNT(p) FROM PlatoMesa p WHERE p.menuId = :m AND p.disponible = true", Long.class)
                .setParameter("m", menu.getId()).getSingleResult();
            long[] ocupados = ocupacion(t.getId(), 0);
            Integer miReserva = em.createQuery(
                    "SELECT r.id FROM ReservaMesa r WHERE r.turnoId = :t AND r.usuarioId = :u", Integer.class)
                .setParameter("t", t.getId()).setParameter("u", principal.getUserId())
                .getResultStream().findFirst().orElse(null);
            ReglasMesa.ModoEdicion modo = gestor ? ReglasMesa.ModoEdicion.LIBRE : modoPara(t);
            return new TurnoProximoResponse(t.getId(), t.getProgramaId(), programas.get(t.getProgramaId()), t.getNombre(),
                t.getFecha(), t.getHoraInicio(),
                menu == null ? null : menu.getPrecioAdulto(), menu == null ? null : menu.getPrecioNino(), platos,
                ocupados[0], aforoAdultos, ocupados[1], aforoNinos, miReserva, modo.name(),
                t.inicio().minusHours(horasBorrado(t)), t.inicio().minusHours(horasEdicion(t)));
        }).toList();
    }

    /** Lo que debe el socio por la reserva: «Menú · Comida del sábado (2 adultos, 1 niño)». */
    private void sincronizarCargo(ReservaMesa reserva, TurnoMesa turno) {
        String personas = reserva.getComensales() + (reserva.getComensales() == 1 ? " adulto" : " adultos")
            + (reserva.getNinos() > 0 ? ", " + reserva.getNinos() + (reserva.getNinos() == 1 ? " niño" : " niños") : "");
        cargos.sincronizar(Movimiento.ORIGEN_MENU, reserva.getId(), CategoriaContable.COMIDAS, reserva.getLocalId(),
            reserva.getUsuarioId(), turno.getFecha(), "Menú · " + turno.getNombre() + " (" + personas + ")",
            reserva.getPrecioTotal(), reserva.getPrecioTotal().signum() > 0 ? "Reserva modificada" : "Reserva sin importe");
    }

    /**
     * Pone al día las reservas ya hechas y sus cargos tras cambiar los precios del menú o el nombre o la fecha del
     * turno. Si tesorería anuló el cargo de una reserva, no se le vuelve a cargar.
     *
     * @param conPrecios si además se recalcula el importe con los precios actuales del menú
     */
    @Transactional
    public void recalcular(TurnoMesa turno, boolean conPrecios) {
        em.flush();
        em.lock(turno, LockModeType.PESSIMISTIC_WRITE);
        MenuMesa menu = menuDeTurno(turno.getId());
        List<ReservaMesa> reservas = em.createQuery("SELECT r FROM ReservaMesa r WHERE r.turnoId = :t ORDER BY r.id", ReservaMesa.class)
            .setParameter("t", turno.getId())
            .getResultList();
        for (ReservaMesa r : reservas) {
            boolean perdonada = r.getPrecioTotal().signum() > 0 && !cargos.tieneCargo(Movimiento.ORIGEN_MENU, r.getId());
            if (conPrecios) {
                r.setPrecioTotal(ReglasMesa.precioReserva(r.getComensales(), r.getNinos(),
                    menu.getPrecioAdulto(), menu.getPrecioNino()));
            }
            if (!perdonada) {
                sincronizarCargo(r, turno);
            }
        }
    }

    /** Suma de adultos y niños ya reservados en el turno, excluyendo {@code excluirReservaId}. */
    private long[] ocupacion(Integer turnoId, Integer excluirReservaId) {
        Object[] fila = (Object[]) em.createQuery(
                "SELECT COALESCE(SUM(r.comensales), 0), COALESCE(SUM(r.ninos), 0) FROM ReservaMesa r "
                    + "WHERE r.turnoId = :turnoId AND r.id <> :excluirId")
            .setParameter("turnoId", turnoId)
            .setParameter("excluirId", excluirReservaId)
            .getSingleResult();
        return new long[] {((Number) fila[0]).longValue(), ((Number) fila[1]).longValue()};
    }

    private Integer resolverLocal(JwtPrincipal principal, Integer localIdSolicitado) {
        if (principal.getLocalId() == null) {
            throw new MesasException(Response.Status.FORBIDDEN, "SIN_LOCAL", "El usuario no tiene local asignado");
        }
        if (localIdSolicitado != null && !localIdSolicitado.equals(principal.getLocalId())) {
            throw new MesasException(Response.Status.FORBIDDEN, "LOCAL_AJENO", "No tienes acceso a ese local");
        }
        return principal.getLocalId();
    }

    /** Un usuario solo ve recursos de su local. Se responde 404 para no revelar la existencia de otros locales. */
    private void verificarLocal(JwtPrincipal principal, Integer localId) {
        if (principal.getLocalId() == null || !principal.getLocalId().equals(localId)) {
            throw new MesasException(Response.Status.NOT_FOUND, "NO_ENCONTRADO", "Recurso no encontrado");
        }
    }

    private TurnoMesa turno(Integer turnoId) {
        TurnoMesa turno = em.find(TurnoMesa.class, turnoId);
        if (turno == null) {
            throw new MesasException(Response.Status.NOT_FOUND, "TURNO_NO_ENCONTRADO", "Turno no encontrado");
        }
        return turno;
    }

    private TurnoMesa bloquearTurno(Integer turnoId) {
        TurnoMesa turno = em.find(TurnoMesa.class, turnoId, LockModeType.PESSIMISTIC_WRITE);
        if (turno == null) {
            throw new MesasException(Response.Status.NOT_FOUND, "TURNO_NO_ENCONTRADO", "Turno no encontrado");
        }
        return turno;
    }

    private TurnoMesa bloquearTurnoDeReserva(Integer reservaId) {
        return em.createQuery("SELECT r.turnoId FROM ReservaMesa r WHERE r.id = :id", Integer.class)
            .setParameter("id", reservaId).getResultStream().findFirst().map(this::bloquearTurno)
            .orElseThrow(() -> new MesasException(Response.Status.NOT_FOUND, "RESERVA_NO_ENCONTRADA", "Reserva no encontrada"));
    }

    private ReservaMesa bloquearReserva(Integer reservaId) {
        ReservaMesa reserva = em.find(ReservaMesa.class, reservaId, LockModeType.PESSIMISTIC_WRITE);
        if (reserva == null) {
            throw new MesasException(Response.Status.NOT_FOUND, "RESERVA_NO_ENCONTRADA", "Reserva no encontrada");
        }
        return reserva;
    }

    private ReservaMesaResponse respuesta(ReservaMesa reserva) {
        List<ComensalMesaResponse> detalle = em.createQuery(
                "SELECT c FROM ReservaMesaComensal c WHERE c.reservaId = :reservaId ORDER BY c.orden", ReservaMesaComensal.class)
            .setParameter("reservaId", reserva.getId())
            .getResultList()
            .stream()
            .map(c -> new ComensalMesaResponse(c.getOrden(), c.getEntrantePlatoId(), c.getPrincipalPlatoId(), c.getPostrePlatoId()))
            .toList();
        String nombre = em.createQuery("SELECT u.nombre FROM Usuario u WHERE u.id = :id", String.class)
            .setParameter("id", reserva.getUsuarioId()).getResultStream().findFirst().orElse(null);
        return new ReservaMesaResponse(reserva.getId(), reserva.getLocalId(), reserva.getTurnoId(), reserva.getUsuarioId(),
            nombre, reserva.getComensales(), reserva.getNinos(), reserva.getPrecioTotal(), detalle);
    }

    private record Calculo(int adultos, int ninos, BigDecimal precio) {}
}
