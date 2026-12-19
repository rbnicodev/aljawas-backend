package com.aljawas.backend.payments.service;

import com.aljawas.backend.shared.paginacion.PeticionPagina;
import com.aljawas.backend.shared.paginacion.Pagina;
import com.aljawas.backend.shared.paginacion.ConsultaPaginada;
import com.aljawas.backend.payments.model.Factura;
import com.aljawas.backend.payments.model.Pago;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.core.Response;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@ApplicationScoped
public class PagoService {

    @PersistenceContext
    private EntityManager em;

    @Inject
    FacturaService facturas;

    /**
     * Registra un cobro. Con factura, la factura se bloquea mientras se valida el cobro para evitar
     * que dos cobros simultáneos superen el pendiente.
     */
    @Transactional
    public Pago registrar(Integer usuarioId, Integer localId, BigDecimal monto, Integer facturaId,
                          String descripcion, String metodoPago, String referencia) {
        if (facturaId != null) {
            Factura factura = em.find(Factura.class, facturaId, LockModeType.PESSIMISTIC_WRITE);
            if (factura == null) {
                throw new PaymentsException(Response.Status.NOT_FOUND, "FACTURA_NO_ENCONTRADA",
                    "Factura no encontrada: " + facturaId);
            }
            if (!factura.getLocalId().equals(localId)) {
                throw new PaymentsException(Response.Status.BAD_REQUEST, "FACTURA_OTRO_LOCAL",
                    "La factura pertenece a otro local");
            }
            if (factura.getUsuarioId() != null && !factura.getUsuarioId().equals(usuarioId)) {
                throw new PaymentsException(Response.Status.BAD_REQUEST, "FACTURA_OTRO_USUARIO",
                    "La factura pertenece a otro usuario");
            }
            BigDecimal pendiente = factura.getImporte().subtract(facturas.cobrado(facturaId));
            if (monto.compareTo(pendiente) > 0) {
                throw new PaymentsException(Response.Status.CONFLICT, "COBRO_SUPERIOR_PENDIENTE",
                    "El cobro (" + monto + " EUR) supera lo pendiente de la factura (" + pendiente + " EUR)");
            }
        }
        Pago pago = new Pago(usuarioId, localId, monto);
        pago.setFacturaId(facturaId);
        pago.setDescripcion(descripcion);
        pago.setMetodoPago(metodoPago);
        pago.setReferencia(referencia);
        em.persist(pago);
        return pago;
    }

    public Optional<Pago> obtenerPorId(Integer id) {
        return Optional.ofNullable(em.find(Pago.class, id));
    }

    public Pagina<Pago> paginaPorLocal(Integer localId, PeticionPagina peticion) {
        return ConsultaPaginada.de(em, Pago.class, "p", "FROM Pago p WHERE p.localId = :localId")
            .param("localId", localId)
            .ordenadaPor("p.fechaCreacion DESC, p.id DESC")
            .pagina(peticion);
    }

    /** Cobros del usuario; con localId solo los de ese local (null = todos, para el god). */
    public Pagina<Pago> paginaPorUsuario(Integer usuarioId, Integer localId, PeticionPagina peticion) {
        String filtroLocal = localId == null ? "" : " AND p.localId = :localId";
        ConsultaPaginada<Pago> consulta = ConsultaPaginada
            .de(em, Pago.class, "p", "FROM Pago p WHERE p.usuarioId = :usuarioId" + filtroLocal)
            .param("usuarioId", usuarioId)
            .ordenadaPor("p.fechaCreacion DESC, p.id DESC");
        if (localId != null) {
            consulta.param("localId", localId);
        }
        return consulta.pagina(peticion);
    }
}
