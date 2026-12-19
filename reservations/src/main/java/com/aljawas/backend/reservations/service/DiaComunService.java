package com.aljawas.backend.reservations.service;

import com.aljawas.backend.reservations.model.DiaComun;
import com.aljawas.backend.shared.error.ApiException;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.PersistenceException;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.core.Response;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@ApplicationScoped
public class DiaComunService {

    @PersistenceContext
    EntityManager em;

    /** Días comunes del rango (incluido), en orden de fecha. localId null = todos los locales (god). */
    public List<DiaComun> entre(Integer localId, LocalDate desde, LocalDate hasta) {
        StringBuilder jpql = new StringBuilder("SELECT d FROM DiaComun d WHERE 1 = 1");
        if (localId != null) jpql.append(" AND d.localId = :local");
        if (desde != null) jpql.append(" AND d.fecha >= :desde");
        if (hasta != null) jpql.append(" AND d.fecha <= :hasta");
        var consulta = em.createQuery(jpql.append(" ORDER BY d.fecha").toString(), DiaComun.class);
        if (localId != null) consulta.setParameter("local", localId);
        if (desde != null) consulta.setParameter("desde", desde);
        if (hasta != null) consulta.setParameter("hasta", hasta);
        return consulta.getResultList();
    }

    public Optional<DiaComun> del(Integer localId, LocalDate fecha) {
        return em.createQuery("SELECT d FROM DiaComun d WHERE d.localId = :local AND d.fecha = :fecha", DiaComun.class)
            .setParameter("local", localId)
            .setParameter("fecha", fecha)
            .getResultStream().findFirst();
    }

    public Optional<DiaComun> porId(Integer id) {
        return Optional.ofNullable(em.find(DiaComun.class, id));
    }

    /**
     * Marca el día como común. Si ya hay una reserva activa ese día, hay que cancelarla antes (DIA_OCUPADO),
     * para que nadie pierda su reserva sin enterarse.
     */
    @Transactional
    public DiaComun crear(Integer localId, LocalDate fecha, String titulo, Integer creadoPor) {
        if (del(localId, fecha).isPresent()) {
            throw new ApiException(Response.Status.CONFLICT, "DIA_COMUN", "Ese día ya es común");
        }
        boolean reservado = !em.createQuery("SELECT r.id FROM ReservaDay r WHERE r.localId = :local "
                + "AND r.fechaReserva = :fecha AND r.cancelada = false")
            .setParameter("local", localId).setParameter("fecha", fecha).setMaxResults(1)
            .getResultList().isEmpty();
        if (reservado) {
            throw new ApiException(Response.Status.CONFLICT, "DIA_OCUPADO",
                "Ese día ya está reservado por un socio. Cancela su reserva antes de marcarlo como común");
        }
        DiaComun dia = new DiaComun();
        dia.localId = localId;
        dia.fecha = fecha;
        dia.titulo = titulo.trim();
        dia.creadoPor = creadoPor;
        try {
            em.persist(dia);
            em.flush();
        } catch (PersistenceException e) {
            throw new ApiException(Response.Status.CONFLICT, "DIA_COMUN", "Ese día ya es común");
        }
        return dia;
    }

    @Transactional
    public void eliminar(Integer id) {
        DiaComun dia = em.find(DiaComun.class, id);
        if (dia != null) {
            em.remove(dia);
        }
    }
}
