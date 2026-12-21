package com.aljawas.backend.reservations.service;

import com.aljawas.backend.reservations.dto.ReservaDayResponseDto;
import com.aljawas.backend.reservations.model.ReservaDay;
import com.aljawas.backend.shared.error.ApiException;
import com.aljawas.backend.shared.paginacion.ConsultaPaginada;
import com.aljawas.backend.shared.paginacion.Pagina;
import com.aljawas.backend.shared.paginacion.PeticionPagina;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.PersistenceException;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.core.Response;

import java.time.LocalDate;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Reservas de día completo. Cada local tiene como mucho una reserva activa (no cancelada) por día;
 * la base de datos lo garantiza con el índice único parcial uk_reservas_day_local_fecha_activa.
 */
@ApplicationScoped
public class ReservaDayService {

    @PersistenceContext
    EntityManager em;

    @Transactional
    public ReservaDay crearReserva(Integer usuarioId, Integer localId, LocalDate fechaReserva, String descripcion,
                                   Integer aprobadaPor) {
        if (diaOcupado(localId, fechaReserva)) {
            throw diaOcupado();
        }
        if (!em.createQuery("SELECT d.id FROM DiaComun d WHERE d.localId = :local AND d.fecha = :fecha")
                .setParameter("local", localId).setParameter("fecha", fechaReserva).getResultList().isEmpty()) {
            throw new ApiException(Response.Status.CONFLICT, "DIA_COMUN",
                "Ese día es común para todo el local y no se puede reservar");
        }
        ReservaDay reserva = new ReservaDay(usuarioId, localId, fechaReserva);
        if (aprobadaPor != null) {
            reserva.setConfirmada(true);
            reserva.decidir(aprobadaPor);
        }
        if (descripcion != null && !descripcion.isBlank()) {
            reserva.setDescripcion(descripcion.trim());
        }
        try {
            em.persist(reserva);
            em.flush();
        } catch (PersistenceException e) {
            // Otro socio ha reservado el mismo día a la vez
            throw diaOcupado();
        }
        return reserva;
    }

    @Transactional
    public ReservaDay actualizarDescripcion(Integer id, String descripcion) {
        ReservaDay reserva = em.find(ReservaDay.class, id);
        if (reserva == null) {
            return null;
        }
        reserva.setDescripcion(descripcion == null || descripcion.isBlank() ? null : descripcion.trim());
        return reserva;
    }

    @Transactional
    public void cancelarReserva(Integer id, String motivo) {
        ReservaDay reserva = em.find(ReservaDay.class, id);
        reserva.setCancelada(true);
        reserva.setMotivoCancelacion(motivo);
    }

    /** Aprueba una reserva pendiente. */
    @Transactional
    public ReservaDay aprobar(Integer id, Integer quien) {
        ReservaDay reserva = pendiente(id);
        reserva.setConfirmada(true);
        reserva.decidir(quien);
        return reserva;
    }

    /** Rechaza una reserva pendiente: queda cancelada con el motivo y el día se libera. */
    @Transactional
    public ReservaDay rechazar(Integer id, Integer quien, String motivo) {
        ReservaDay reserva = pendiente(id);
        reserva.setCancelada(true);
        reserva.setRechazada(true);
        reserva.setMotivoCancelacion(motivo);
        reserva.decidir(quien);
        return reserva;
    }

    /** Reservas pendientes de aprobar del local, de hoy en adelante, por fecha. */
    public List<ReservaDay> pendientes(Integer localId) {
        return em.createQuery("SELECT r FROM ReservaDay r WHERE r.localId = :l AND r.cancelada = false "
                + "AND r.confirmada = false AND r.fechaReserva >= :hoy ORDER BY r.fechaReserva, r.id", ReservaDay.class)
            .setParameter("l", localId)
            .setParameter("hoy", LocalDate.now())
            .getResultList();
    }

    private ReservaDay pendiente(Integer id) {
        ReservaDay reserva = em.find(ReservaDay.class, id, jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
        if (reserva == null) {
            throw new ApiException(Response.Status.NOT_FOUND, "NO_ENCONTRADO", "Reserva no encontrada");
        }
        if (Boolean.TRUE.equals(reserva.getCancelada()) || Boolean.TRUE.equals(reserva.getConfirmada())) {
            throw new ApiException(Response.Status.CONFLICT, "YA_DECIDIDA",
                Boolean.TRUE.equals(reserva.getConfirmada()) ? "Esa reserva ya está aprobada"
                    : "Esa reserva ya no está activa");
        }
        return reserva;
    }

    public Optional<ReservaDay> obtenerPorId(Integer id) {
        return Optional.ofNullable(em.find(ReservaDay.class, id));
    }

    /** Usuario activo de ese local, para reservar en su nombre. */
    public boolean usuarioDelLocal(Integer usuarioId, Integer localId) {
        return !em.createQuery("SELECT u.id FROM Usuario u WHERE u.id = :id AND u.localId = :local AND u.activo = true")
            .setParameter("id", usuarioId)
            .setParameter("local", localId)
            .getResultList().isEmpty();
    }

    /**
     * Reservas no canceladas. Cada filtro null no se aplica (localId null = todos los locales, solo para el god).
     * Con rango de fechas se ordenan por fecha ascendente (calendario); si no, de la más reciente a la más antigua.
     */
    public Pagina<ReservaDay> pagina(Integer localId, Integer usuarioId, LocalDate fecha,
                                     LocalDate desde, LocalDate hasta, PeticionPagina peticion) {
        StringBuilder where = new StringBuilder("FROM ReservaDay r WHERE r.cancelada = false");
        Map<String, Object> params = new HashMap<>();
        filtro(where, params, localId, "r.localId = :localId", "localId");
        filtro(where, params, usuarioId, "r.usuarioId = :usuarioId", "usuarioId");
        filtro(where, params, fecha, "r.fechaReserva = :fecha", "fecha");
        filtro(where, params, desde, "r.fechaReserva >= :desde", "desde");
        filtro(where, params, hasta, "r.fechaReserva <= :hasta", "hasta");
        boolean rango = desde != null || hasta != null;
        ConsultaPaginada<ReservaDay> consulta = ConsultaPaginada.de(em, ReservaDay.class, "r", where.toString())
            .ordenadaPor(rango ? "r.fechaReserva ASC, r.id ASC" : "r.fechaReserva DESC, r.id DESC");
        params.forEach(consulta::param);
        return consulta.pagina(peticion);
    }

    /** Nombres de los socios, por id. */
    public Map<Integer, String> nombres(Collection<Integer> usuarioIds) {
        Map<Integer, String> nombres = new HashMap<>();
        if (usuarioIds.isEmpty()) {
            return nombres;
        }
        List<Object[]> filas = em.createQuery("SELECT u.id, u.nombre FROM Usuario u WHERE u.id IN :ids", Object[].class)
            .setParameter("ids", usuarioIds)
            .getResultList();
        filas.forEach(f -> nombres.put((Integer) f[0], (String) f[1]));
        return nombres;
    }

    public ReservaDayResponseDto convertirADto(ReservaDay reserva, String usuarioNombre) {
        ReservaDayResponseDto dto = new ReservaDayResponseDto(
            reserva.getId(),
            reserva.getUsuarioId(),
            reserva.getLocalId(),
            reserva.getFechaReserva(),
            reserva.getDescripcion(),
            reserva.getConfirmada(),
            reserva.getCancelada(),
            reserva.getMotivoCancelacion(),
            reserva.getFechaCreacion(),
            reserva.getFechaActualizacion()
        );
        dto.setUsuarioNombre(usuarioNombre);
        dto.setRechazada(reserva.getRechazada());
        return dto;
    }

    public ReservaDayResponseDto convertirADto(ReservaDay reserva) {
        return convertirADto(reserva, nombres(List.of(reserva.getUsuarioId())).get(reserva.getUsuarioId()));
    }

    private boolean diaOcupado(Integer localId, LocalDate fecha) {
        return !em.createQuery("SELECT r.id FROM ReservaDay r WHERE r.localId = :local AND r.fechaReserva = :fecha "
                + "AND r.cancelada = false")
            .setParameter("local", localId)
            .setParameter("fecha", fecha)
            .setMaxResults(1)
            .getResultList().isEmpty();
    }

    private static ApiException diaOcupado() {
        return new ApiException(Response.Status.CONFLICT, "DIA_OCUPADO", "Ese día ya está reservado");
    }

    private static void filtro(StringBuilder where, Map<String, Object> params, Object valor, String condicion,
                               String nombre) {
        if (valor != null) {
            where.append(" AND ").append(condicion);
            params.put(nombre, valor);
        }
    }
}
