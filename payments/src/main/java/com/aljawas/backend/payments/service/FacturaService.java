package com.aljawas.backend.payments.service;

import com.aljawas.backend.shared.paginacion.PeticionPagina;
import com.aljawas.backend.shared.paginacion.Pagina;
import com.aljawas.backend.shared.paginacion.ConsultaPaginada;
import com.aljawas.backend.payments.dto.FacturaResponseDto;
import com.aljawas.backend.payments.model.Factura;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.core.Response;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@ApplicationScoped
public class FacturaService {

    @PersistenceContext
    private EntityManager em;

    @Transactional
    public Factura crear(Integer localId, Integer usuarioId, String concepto, String descripcion, BigDecimal importe) {
        if (buscarBloqueada(localId, usuarioId, concepto) != null) {
            throw new PaymentsException(Response.Status.CONFLICT, "FACTURA_DUPLICADA",
                "Ya existe una factura de concepto '" + concepto + "' para este " + (usuarioId == null ? "local" : "usuario"));
        }
        Factura factura = new Factura(localId, usuarioId, concepto, descripcion, importe);
        em.persist(factura);
        return factura;
    }

    /**
     * Fija el importe de la factura de un usuario y concepto, creándola si no existe.
     * Un importe no puede quedar por debajo de lo ya cobrado.
     */
    @Transactional
    public Factura fijarImporte(Integer localId, Integer usuarioId, String concepto, String descripcion, BigDecimal importe) {
        Factura factura = buscarBloqueada(localId, usuarioId, concepto);
        if (factura == null) {
            factura = new Factura(localId, usuarioId, concepto, descripcion, importe);
            em.persist(factura);
            return factura;
        }
        BigDecimal cobrado = cobrado(factura.getId());
        if (importe.compareTo(cobrado) < 0) {
            throw new PaymentsException(Response.Status.CONFLICT, "IMPORTE_INFERIOR_COBRADO",
                "El importe no puede ser inferior a lo ya cobrado (" + cobrado + " EUR)");
        }
        factura.setImporte(importe);
        return factura;
    }

    public Optional<Factura> obtenerPorId(Integer id) {
        return Optional.ofNullable(em.find(Factura.class, id));
    }

    public Pagina<Factura> paginaPorLocal(Integer localId, PeticionPagina peticion) {
        return ConsultaPaginada.de(em, Factura.class, "f", "FROM Factura f WHERE f.localId = :localId")
            .param("localId", localId)
            .ordenadaPor("f.fechaCreacion DESC, f.id DESC")
            .pagina(peticion);
    }

    /** Facturas del usuario y comunes del local. */
    public Pagina<Factura> paginaPorUsuario(Integer localId, Integer usuarioId, PeticionPagina peticion) {
        return ConsultaPaginada.de(em, Factura.class, "f",
                "FROM Factura f WHERE f.localId = :localId AND (f.usuarioId = :usuarioId OR f.usuarioId IS NULL)")
            .param("localId", localId)
            .param("usuarioId", usuarioId)
            .ordenadaPor("f.fechaCreacion DESC, f.id DESC")
            .pagina(peticion);
    }

    /** Página de facturas con lo cobrado y pendiente de cada una. */
    public Pagina<FacturaResponseDto> convertirADtos(Pagina<Factura> pagina) {
        return new Pagina<>(convertirADtos(pagina.items()), pagina.total(), pagina.page(), pagina.pageSize());
    }

    public BigDecimal cobrado(Integer facturaId) {
        return em.createQuery("SELECT COALESCE(SUM(p.monto), 0) FROM Pago p WHERE p.facturaId = :facturaId", BigDecimal.class)
            .setParameter("facturaId", facturaId)
            .getSingleResult();
    }

    public List<FacturaResponseDto> convertirADtos(List<Factura> facturas) {
        if (facturas.isEmpty()) {
            return List.of();
        }
        List<Integer> ids = facturas.stream().map(Factura::getId).collect(Collectors.toList());
        Map<Integer, BigDecimal> cobradoPorFactura = new HashMap<>();
        em.createQuery(
                "SELECT p.facturaId, SUM(p.monto) FROM Pago p WHERE p.facturaId IN :ids GROUP BY p.facturaId", Object[].class)
            .setParameter("ids", ids)
            .getResultList()
            .forEach(fila -> cobradoPorFactura.put((Integer) fila[0], (BigDecimal) fila[1]));

        return facturas.stream()
            .map(f -> new FacturaResponseDto(f, cobradoPorFactura.getOrDefault(f.getId(), BigDecimal.ZERO)))
            .collect(Collectors.toList());
    }

    private Factura buscarBloqueada(Integer localId, Integer usuarioId, String concepto) {
        String condicionUsuario = usuarioId == null ? "f.usuarioId IS NULL" : "f.usuarioId = :usuarioId";
        var query = em.createQuery(
            "SELECT f FROM Factura f WHERE f.localId = :localId AND f.concepto = :concepto AND " + condicionUsuario,
            Factura.class)
            .setParameter("localId", localId)
            .setParameter("concepto", concepto)
            .setLockMode(LockModeType.PESSIMISTIC_WRITE);
        if (usuarioId != null) {
            query.setParameter("usuarioId", usuarioId);
        }
        return query.getResultStream().findFirst().orElse(null);
    }
}
