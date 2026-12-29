package com.aljawas.backend.payments.service;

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
 * Cargos que registra el sistema en la cuenta de un socio, ligados a lo que los origina: una reserva de mesa
 * ({@link Movimiento#ORIGEN_MENU}) o un consumo de existencias ({@link Movimiento#ORIGEN_INVENTARIO}). Cuando cambia,
 * el cargo anterior se anula y se crea otro.
 */
@ApplicationScoped
public class CargosAutomaticosService {

    @PersistenceContext
    EntityManager em;

    @Inject
    TesoreriaService tesoreria;

    /**
     * Deja un único cargo vigente con estos datos (o ninguno si el importe es cero).
     *
     * @param categoria código de la categoría de sistema
     * @param motivo    con el que se anula el cargo anterior, si lo hay
     */
    @Transactional
    public void sincronizar(String origen, Integer ref, String categoria, Integer localId, Integer usuarioId,
                            LocalDate fecha, String concepto, BigDecimal importe, String motivo) {
        List<Movimiento> actuales = vigentes(origen, ref);
        if (importe == null || importe.signum() <= 0) {
            actuales.forEach(m -> m.anular(null, motivo));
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
        actuales.forEach(m -> m.anular(null, motivo));
        Movimiento cargo = new Movimiento();
        cargo.setLocalId(localId);
        cargo.setTipo(Movimiento.Tipo.CARGO);
        cargo.setFecha(fecha);
        cargo.setConcepto(texto);
        cargo.setImporte(importe);
        cargo.setCategoriaId(tesoreria.categoriaDeSistema(categoria));
        cargo.setUsuarioId(usuarioId);
        cargo.setOrigen(origen);
        cargo.setOrigenRef(ref.toString());
        em.persist(cargo);
    }

    @Transactional
    public void anular(String origen, Integer ref, String motivo) {
        vigentes(origen, ref).forEach(m -> m.anular(null, motivo));
    }

    public boolean tieneCargo(String origen, Integer ref) {
        return !vigentes(origen, ref).isEmpty();
    }

    private List<Movimiento> vigentes(String origen, Integer ref) {
        return em.createQuery("FROM Movimiento m WHERE m.origen = :o AND m.origenRef = :r AND m.anulado = false",
                Movimiento.class)
            .setParameter("o", origen)
            .setParameter("r", ref.toString())
            .getResultList();
    }
}
