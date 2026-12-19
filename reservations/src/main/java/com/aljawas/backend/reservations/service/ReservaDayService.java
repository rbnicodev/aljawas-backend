package com.aljawas.backend.reservations.service;

import com.aljawas.backend.shared.paginacion.PeticionPagina;
import com.aljawas.backend.shared.paginacion.Pagina;
import com.aljawas.backend.shared.paginacion.ConsultaPaginada;
import com.aljawas.backend.reservations.model.ReservaDay;
import com.aljawas.backend.reservations.dto.ReservaDayResponseDto;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@ApplicationScoped
public class ReservaDayService {
    
    @PersistenceContext
    private EntityManager em;
    
    @Transactional
    public ReservaDay crearReserva(Integer usuarioId, Integer localId, LocalDate fechaReserva, String descripcion) {
        ReservaDay reserva = new ReservaDay(usuarioId, localId, fechaReserva);
        if (descripcion != null && !descripcion.trim().isEmpty()) {
            reserva.setDescripcion(descripcion);
        }
        em.persist(reserva);
        return reserva;
    }
    
    @Transactional
    public ReservaDay actualizarReserva(Integer id, String descripcion, Boolean confirmada) {
        ReservaDay reserva = em.find(ReservaDay.class, id);
        if (reserva == null) {
            return null;
        }
        
        if (descripcion != null) {
            reserva.setDescripcion(descripcion);
        }
        if (confirmada != null) {
            reserva.setConfirmada(confirmada);
        }
        
        em.merge(reserva);
        return reserva;
    }
    
    @Transactional
    public boolean cancelarReserva(Integer id, String motivo) {
        ReservaDay reserva = em.find(ReservaDay.class, id);
        if (reserva == null) {
            return false;
        }
        
        reserva.setCancelada(true);
        reserva.setMotivoCancelacion(motivo);
        em.merge(reserva);
        return true;
    }
    
    public Optional<ReservaDay> obtenerPorId(Integer id) {
        try {
            ReservaDay reserva = em.find(ReservaDay.class, id);
            return Optional.ofNullable(reserva);
        } catch (Exception e) {
            return Optional.empty();
        }
    }
    
    /**
     * Reservas no canceladas, de la fecha más reciente a la más antigua. Cada filtro null no se aplica
     * (localId null = todos los locales, solo para el god).
     */
    public Pagina<ReservaDay> pagina(Integer localId, Integer usuarioId, LocalDate fecha, PeticionPagina peticion) {
        StringBuilder desde = new StringBuilder("FROM ReservaDay r WHERE r.cancelada = false");
        if (localId != null) {
            desde.append(" AND r.localId = :localId");
        }
        if (usuarioId != null) {
            desde.append(" AND r.usuarioId = :usuarioId");
        }
        if (fecha != null) {
            desde.append(" AND r.fechaReserva = :fecha");
        }
        ConsultaPaginada<ReservaDay> consulta = ConsultaPaginada.de(em, ReservaDay.class, "r", desde.toString())
            .ordenadaPor("r.fechaReserva DESC, r.id DESC");
        if (localId != null) {
            consulta.param("localId", localId);
        }
        if (usuarioId != null) {
            consulta.param("usuarioId", usuarioId);
        }
        if (fecha != null) {
            consulta.param("fecha", fecha);
        }
        return consulta.pagina(peticion);
    }

    public ReservaDayResponseDto convertirADto(ReservaDay reserva) {
        if (reserva == null) {
            return null;
        }
        return new ReservaDayResponseDto(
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
    }
}
