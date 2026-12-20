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
 * Cargo ligado a un consumo de existencias: lo que el socio debe por lo que gastó y aún no ha repuesto. Cuando
 * repone una parte, el cargo se anula y se crea otro por lo que queda; si lo repone todo, se anula sin más.
 */
@ApplicationScoped
public class CargosInventarioService {

    @PersistenceContext
    EntityManager em;

    @Inject
    TesoreriaService tesoreria;

    /** Deja un único cargo vigente con este importe (o ninguno si es cero). */
    @Transactional
    public void sincronizar(Integer localId, Integer usuarioId, Integer consumoId, LocalDate fecha, String concepto,
                            BigDecimal importe, String motivo) {
        List<Movimiento> actuales = vigentes(consumoId);
        if (importe == null || importe.signum() <= 0) {
            actuales.forEach(m -> m.anular(null, motivo));
            return;
        }
        String texto = TesoreriaService.recortar(concepto);
        if (actuales.size() == 1) {
            Movimiento m = actuales.getFirst();
            if (m.getImporte().compareTo(importe) == 0 && m.getConcepto().equals(texto)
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
        cargo.setCategoriaId(tesoreria.categoriaDeSistema(CategoriaContable.CONSUMICIONES));
        cargo.setUsuarioId(usuarioId);
        cargo.setOrigen(Movimiento.ORIGEN_INVENTARIO);
        cargo.setOrigenRef(consumoId.toString());
        em.persist(cargo);
    }

    private List<Movimiento> vigentes(Integer consumoId) {
        return em.createQuery("FROM Movimiento m WHERE m.origen = :o AND m.origenRef = :r AND m.anulado = false",
                Movimiento.class)
            .setParameter("o", Movimiento.ORIGEN_INVENTARIO)
            .setParameter("r", consumoId.toString())
            .getResultList();
    }
}
