package com.aljawas.backend.payments.service;

import com.aljawas.backend.payments.model.CategoriaContable;
import com.aljawas.backend.payments.model.Movimiento;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/**
 * Cargo de menús ligado a una reserva de mesa: lo que el socio debe por ella. Si la reserva cambia de importe,
 * el cargo anterior se anula y se crea otro; si se borra, se anula. Los cargos los registra el sistema.
 */
@ApplicationScoped
public class CargosMenuService {

    @PersistenceContext
    EntityManager em;

    @Inject
    TesoreriaService tesoreria;

    @Transactional
    public void sincronizar(Integer localId, Integer usuarioId, Integer reservaId, LocalDate fecha, String concepto,
                            BigDecimal importe) {
        List<Movimiento> actuales = vigentes(reservaId);
        if (importe == null || importe.signum() <= 0) {
            actuales.forEach(m -> m.anular(null, "Reserva sin importe"));
            return;
        }
        String texto = TesoreriaService.recortar(concepto);
        if (actuales.size() == 1) {
            Movimiento m = actuales.getFirst();
            if (m.getImporte().compareTo(importe) == 0 && m.getFecha().equals(fecha) && m.getConcepto().equals(texto)
                    && Objects.equals(m.getUsuarioId(), usuarioId)) {
                return;
            }
        }
        actuales.forEach(m -> m.anular(null, "Reserva modificada"));
        Movimiento cargo = new Movimiento();
        cargo.setLocalId(localId);
        cargo.setTipo(Movimiento.Tipo.CARGO);
        cargo.setFecha(fecha);
        cargo.setConcepto(texto);
        cargo.setImporte(importe);
        cargo.setCategoriaId(tesoreria.categoriaDeSistema(CategoriaContable.COMIDAS));
        cargo.setUsuarioId(usuarioId);
        cargo.setOrigen(Movimiento.ORIGEN_MENU);
        cargo.setOrigenRef(reservaId.toString());
        em.persist(cargo);
    }

    @Transactional
    public void anular(Integer reservaId) {
        vigentes(reservaId).forEach(m -> m.anular(null, "Reserva cancelada"));
    }

    private List<Movimiento> vigentes(Integer reservaId) {
        return em.createQuery("FROM Movimiento m WHERE m.origen = :o AND m.origenRef = :r AND m.anulado = false",
                Movimiento.class)
            .setParameter("o", Movimiento.ORIGEN_MENU)
            .setParameter("r", reservaId.toString())
            .getResultList();
    }
}
