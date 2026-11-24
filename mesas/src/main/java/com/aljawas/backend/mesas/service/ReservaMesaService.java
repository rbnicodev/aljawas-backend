package com.aljawas.backend.mesas.service;

import com.aljawas.backend.auth.filter.JwtSecurityContext.JwtPrincipal;
import com.aljawas.backend.mesas.dto.ComensalMesaRequest;
import com.aljawas.backend.mesas.dto.ComensalMesaResponse;
import com.aljawas.backend.mesas.dto.DisponibilidadTurnoResponse;
import com.aljawas.backend.mesas.dto.ReservaMesaRequest;
import com.aljawas.backend.mesas.dto.ReservaMesaResponse;
import com.aljawas.backend.mesas.logic.ReglasMesa;
import com.aljawas.backend.mesas.model.MenuMesa;
import com.aljawas.backend.mesas.model.PlatoMesa;
import com.aljawas.backend.mesas.model.ReservaMesa;
import com.aljawas.backend.mesas.model.ReservaMesaComensal;
import com.aljawas.backend.mesas.model.TurnoMesa;
import com.aljawas.backend.payments.model.Pago;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.core.Response;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * Reservas de mesa por turno. El turno se bloquea (PESSIMISTIC_WRITE) en cada mutación para que el aforo
 * no pueda sobrepasarse con reservas concurrentes. Todas las reservas de un usuario en un local van al
 * mismo pago pendiente (concepto menus_mesa), que suma el importe de todas ellas.
 */
@ApplicationScoped
public class ReservaMesaService {

    public static final String PERMISO_GESTIONAR = "mesas.gestionar";
    static final String CONCEPTO_PAGO = "menus_mesa";
    private static final String ESTADO_PENDIENTE = "pendiente";

    @PersistenceContext
    private EntityManager em;

    @Inject
    PermisosService permisos;

    @Inject
    ParametrosMesaService parametros;

    @Transactional
    public ReservaMesaResponse crear(JwtPrincipal principal, Integer turnoId, ReservaMesaRequest req) {
        TurnoMesa turno = bloquearTurno(turnoId);
        verificarLocal(principal, turno.getLocalId());
        if (!ReglasMesa.dentroDePlazo(LocalDateTime.now(), turno.inicio(), 0)) {
            throw new MesasException(Response.Status.CONFLICT, "TURNO_INICIADO", "El turno ya ha comenzado");
        }
        boolean yaReservo = em.createQuery(
                "SELECT COUNT(r) FROM ReservaMesa r WHERE r.turnoId = :turnoId AND r.usuarioId = :usuarioId", Long.class)
            .setParameter("turnoId", turnoId)
            .setParameter("usuarioId", principal.getUserId())
            .getSingleResult() > 0;
        if (yaReservo) {
            throw new MesasException(Response.Status.CONFLICT, "RESERVA_EXISTENTE", "Ya tienes una reserva para este turno");
        }

        Calculo calculo = calcular(turno, req, 0);
        ReservaMesa reserva = new ReservaMesa();
        reserva.setLocalId(turno.getLocalId());
        reserva.setTurnoId(turnoId);
        reserva.setUsuarioId(principal.getUserId());
        aplicar(reserva, calculo);
        em.persist(reserva);
        em.flush();
        guardarComensales(reserva.getId(), req.comensales());
        enlazarPago(reserva);
        return respuesta(reserva);
    }

    @Transactional
    public ReservaMesaResponse actualizar(JwtPrincipal principal, Integer reservaId, ReservaMesaRequest req) {
        ReservaMesa reserva = bloquearReserva(reservaId);
        verificarLocal(principal, reserva.getLocalId());
        TurnoMesa turno = bloquearTurno(reserva.getTurnoId());
        boolean gestor = permisos.tiene(principal, PERMISO_GESTIONAR);
        verificarAcceso(principal, reserva, turno, gestor, ParametrosMesaService.HORAS_LIMITE_EDICION);
        verificarPagoPendiente(reserva);

        Calculo calculo = calcular(turno, req, reserva.getId());
        em.createQuery("DELETE FROM ReservaMesaComensal c WHERE c.reservaId = :reservaId")
            .setParameter("reservaId", reserva.getId())
            .executeUpdate();
        aplicar(reserva, calculo);
        guardarComensales(reserva.getId(), req.comensales());
        enlazarPago(reserva);
        return respuesta(reserva);
    }

    @Transactional
    public void eliminar(JwtPrincipal principal, Integer reservaId) {
        ReservaMesa reserva = bloquearReserva(reservaId);
        verificarLocal(principal, reserva.getLocalId());
        TurnoMesa turno = bloquearTurno(reserva.getTurnoId());
        boolean gestor = permisos.tiene(principal, PERMISO_GESTIONAR);
        verificarAcceso(principal, reserva, turno, gestor, ParametrosMesaService.HORAS_LIMITE_BORRADO);
        verificarPagoPendiente(reserva);

        Integer pagoId = reserva.getPagoId();
        em.createQuery("DELETE FROM ReservaMesaComensal c WHERE c.reservaId = :reservaId")
            .setParameter("reservaId", reserva.getId())
            .executeUpdate();
        em.remove(reserva);
        if (pagoId != null) {
            recalcularPago(pagoId);
        }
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
        permisos.requerir(principal, PERMISO_GESTIONAR);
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

    private void verificarAcceso(JwtPrincipal principal, ReservaMesa reserva, TurnoMesa turno, boolean gestor, String parametroHoras) {
        boolean propia = Objects.equals(reserva.getUsuarioId(), principal.getUserId());
        if (!propia && !gestor) {
            throw new MesasException(Response.Status.FORBIDDEN, "RESERVA_NO_PROPIA", "Solo puedes modificar tus propias reservas");
        }
        if (!gestor) {
            int horas = parametros.entero(turno.getLocalId(), parametroHoras);
            if (!ReglasMesa.dentroDePlazo(LocalDateTime.now(), turno.inicio(), horas)) {
                throw new MesasException(Response.Status.CONFLICT, "FUERA_DE_PLAZO",
                    "Fuera del plazo permitido (" + horas + " horas antes del turno)");
            }
        }
    }

    private void verificarPagoPendiente(ReservaMesa reserva) {
        if (reserva.getPagoId() == null) {
            return;
        }
        Pago pago = em.find(Pago.class, reserva.getPagoId());
        if (pago != null && !ESTADO_PENDIENTE.equals(pago.getEstado())) {
            throw new MesasException(Response.Status.CONFLICT, "PAGO_REALIZADO",
                "La reserva ya está incluida en un pago realizado y no puede modificarse");
        }
    }

    /**
     * Enlaza la reserva con el pago pendiente del usuario (creándolo si hace falta) y recalcula su importe.
     */
    private void enlazarPago(ReservaMesa reserva) {
        if (reserva.getPagoId() == null && reserva.getPrecioTotal().signum() > 0) {
            Pago pago = pagoPendiente(reserva.getUsuarioId(), reserva.getLocalId());
            if (pago == null) {
                pago = new Pago(reserva.getUsuarioId(), reserva.getLocalId(), reserva.getPrecioTotal().doubleValue());
                pago.setEstado(ESTADO_PENDIENTE);
                pago.setConcepto(CONCEPTO_PAGO);
                pago.setDescripcion("Menús de mesas (turnos)");
                em.persist(pago);
                em.flush();
            }
            reserva.setPagoId(pago.getId());
        }
        if (reserva.getPagoId() != null) {
            recalcularPago(reserva.getPagoId());
        }
    }

    /**
     * Recalcula el importe del pago como suma de sus reservas. Si ya no quedan importes, elimina el pago
     * (la restricción de la BBDD exige monto > 0 y los pagos pendientes vacíos no tienen sentido).
     */
    private void recalcularPago(Integer pagoId) {
        em.flush();
        Pago pago = em.find(Pago.class, pagoId);
        if (pago == null) {
            return;
        }
        List<ReservaMesa> reservas = em.createQuery("SELECT r FROM ReservaMesa r WHERE r.pagoId = :pagoId", ReservaMesa.class)
            .setParameter("pagoId", pagoId)
            .getResultList();
        BigDecimal total = reservas.stream()
            .map(ReservaMesa::getPrecioTotal)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (total.signum() > 0) {
            pago.setMonto(total.doubleValue());
            return;
        }
        reservas.forEach(r -> r.setPagoId(null));
        em.flush();
        em.remove(pago);
    }

    private Pago pagoPendiente(Integer usuarioId, Integer localId) {
        List<Pago> pagos = em.createQuery(
                "SELECT p FROM Pago p WHERE p.usuarioId = :usuarioId AND p.localId = :localId "
                    + "AND p.concepto = :concepto AND p.estado = :estado", Pago.class)
            .setParameter("usuarioId", usuarioId)
            .setParameter("localId", localId)
            .setParameter("concepto", CONCEPTO_PAGO)
            .setParameter("estado", ESTADO_PENDIENTE)
            .getResultList();
        return pagos.isEmpty() ? null : pagos.get(0);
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
        if (Boolean.TRUE.equals(principal.isGod())) {
            if (localIdSolicitado == null) {
                throw new MesasException(Response.Status.BAD_REQUEST, "LOCAL_REQUERIDO", "Indica localId");
            }
            return localIdSolicitado;
        }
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
        if (Boolean.TRUE.equals(principal.isGod())) {
            return;
        }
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
        return new ReservaMesaResponse(reserva.getId(), reserva.getLocalId(), reserva.getTurnoId(), reserva.getUsuarioId(),
            reserva.getComensales(), reserva.getNinos(), reserva.getPrecioTotal(), reserva.getPagoId(), detalle);
    }

    private record Calculo(int adultos, int ninos, BigDecimal precio) {}
}
