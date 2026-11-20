package com.aljawas.backend.reservations.service;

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
    
    public List<ReservaDay> obtenerPorUsuario(Integer usuarioId) {
        try {
            return em.createQuery(
                "SELECT r FROM ReservaDay r WHERE r.usuarioId = :usuarioId AND r.cancelada = false ORDER BY r.fechaReserva DESC",
                ReservaDay.class
            ).setParameter("usuarioId", usuarioId)
            .getResultList();
        } catch (Exception e) {
            return List.of();
        }
    }
    
    public List<ReservaDay> obtenerPorLocal(Integer localId) {
        try {
            return em.createQuery(
                "SELECT r FROM ReservaDay r WHERE r.localId = :localId AND r.cancelada = false ORDER BY r.fechaReserva DESC",
                ReservaDay.class
            ).setParameter("localId", localId)
            .getResultList();
        } catch (Exception e) {
            return List.of();
        }
    }
    
    public List<ReservaDay> obtenerPorFecha(LocalDate fecha) {
        try {
            return em.createQuery(
                "SELECT r FROM ReservaDay r WHERE r.fechaReserva = :fecha AND r.cancelada = false ORDER BY r.usuarioId",
                ReservaDay.class
            ).setParameter("fecha", fecha)
            .getResultList();
        } catch (Exception e) {
            return List.of();
        }
    }
    
    public List<ReservaDay> obtenerPorRangoFechas(LocalDate desde, LocalDate hasta) {
        try {
            return em.createQuery(
                "SELECT r FROM ReservaDay r WHERE r.fechaReserva BETWEEN :desde AND :hasta AND r.cancelada = false ORDER BY r.fechaReserva",
                ReservaDay.class
            ).setParameter("desde", desde)
            .setParameter("hasta", hasta)
            .getResultList();
        } catch (Exception e) {
            return List.of();
        }
    }
    
    public List<ReservaDay> obtenerTodas() {
        try {
            return em.createQuery(
                "SELECT r FROM ReservaDay r WHERE r.cancelada = false ORDER BY r.fechaReserva DESC",
                ReservaDay.class
            ).getResultList();
        } catch (Exception e) {
            return List.of();
        }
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
