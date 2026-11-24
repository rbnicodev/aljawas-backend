package com.aljawas.backend.payments.service;

import com.aljawas.backend.payments.model.Pago;
import com.aljawas.backend.payments.dto.PagoResponseDto;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@ApplicationScoped
public class PagoService {
    
    @PersistenceContext
    private EntityManager em;
    
    @Transactional
    public Pago crearPago(Integer usuarioId, Integer localId, BigDecimal monto, 
                         String descripcion, String metodoPago, String referencia) {
        Pago pago = new Pago(usuarioId, localId, monto);
        if (descripcion != null && !descripcion.trim().isEmpty()) {
            pago.setDescripcion(descripcion);
        }
        if (metodoPago != null && !metodoPago.trim().isEmpty()) {
            pago.setMetodoPago(metodoPago);
        }
        if (referencia != null && !referencia.trim().isEmpty()) {
            pago.setReferencia(referencia);
        }
        em.persist(pago);
        return pago;
    }
    
    public Optional<Pago> obtenerPorId(Integer id) {
        try {
            Pago pago = em.find(Pago.class, id);
            return Optional.ofNullable(pago);
        } catch (Exception e) {
            return Optional.empty();
        }
    }
    
    public List<Pago> obtenerPorUsuario(Integer usuarioId) {
        try {
            return em.createQuery(
                "SELECT p FROM Pago p WHERE p.usuarioId = :usuarioId ORDER BY p.fechaCreacion DESC",
                Pago.class
            ).setParameter("usuarioId", usuarioId)
            .getResultList();
        } catch (Exception e) {
            return List.of();
        }
    }
    
    public List<Pago> obtenerPorLocal(Integer localId) {
        try {
            return em.createQuery(
                "SELECT p FROM Pago p WHERE p.localId = :localId ORDER BY p.fechaCreacion DESC",
                Pago.class
            ).setParameter("localId", localId)
            .getResultList();
        } catch (Exception e) {
            return List.of();
        }
    }
    
    public List<Pago> obtenerPorRangoFechas(Integer usuarioId, LocalDateTime desde, LocalDateTime hasta) {
        try {
            return em.createQuery(
                "SELECT p FROM Pago p WHERE p.usuarioId = :usuarioId AND p.fechaCreacion BETWEEN :desde AND :hasta ORDER BY p.fechaCreacion DESC",
                Pago.class
            ).setParameter("usuarioId", usuarioId)
            .setParameter("desde", desde)
            .setParameter("hasta", hasta)
            .getResultList();
        } catch (Exception e) {
            return List.of();
        }
    }
    
    public BigDecimal obtenerSaldoUsuario(Integer usuarioId) {
        try {
            BigDecimal total = em.createQuery(
                "SELECT COALESCE(SUM(p.monto), 0) FROM Pago p WHERE p.usuarioId = :usuarioId",
                BigDecimal.class
            ).setParameter("usuarioId", usuarioId)
            .getSingleResult();
            return total != null ? total : BigDecimal.ZERO;
        } catch (Exception e) {
            return BigDecimal.ZERO;
        }
    }
    
    public List<Pago> obtenerTodos() {
        try {
            return em.createQuery(
                "SELECT p FROM Pago p ORDER BY p.fechaCreacion DESC",
                Pago.class
            ).getResultList();
        } catch (Exception e) {
            return List.of();
        }
    }
    
    public PagoResponseDto convertirADto(Pago pago) {
        if (pago == null) {
            return null;
        }
        return new PagoResponseDto(
            pago.getId(),
            pago.getUsuarioId(),
            pago.getLocalId(),
            pago.getMonto(),
            pago.getDescripcion(),
            pago.getMetodoPago(),
            pago.getReferencia(),
            pago.getEstado(),
            pago.getFechaCreacion(),
            pago.getFechaActualizacion()
        );
    }
}
