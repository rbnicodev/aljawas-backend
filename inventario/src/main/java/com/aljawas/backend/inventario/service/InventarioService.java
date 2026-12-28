package com.aljawas.backend.inventario.service;

import com.aljawas.backend.inventario.dto.CantidadRequest;
import com.aljawas.backend.inventario.dto.CompraRequest;
import com.aljawas.backend.inventario.dto.MovimientoInventarioResponse;
import com.aljawas.backend.inventario.dto.PendienteResponse;
import com.aljawas.backend.inventario.dto.ProductoRequest;
import com.aljawas.backend.inventario.dto.ProductoResponse;
import com.aljawas.backend.inventario.dto.RecuentoRequest;
import com.aljawas.backend.inventario.model.MovimientoInventario;
import com.aljawas.backend.inventario.model.MovimientoInventario.Tipo;
import com.aljawas.backend.inventario.model.Producto;
import com.aljawas.backend.payments.dto.MovimientoRequest;
import com.aljawas.backend.payments.model.CategoriaContable;
import com.aljawas.backend.payments.model.Movimiento;
import com.aljawas.backend.payments.service.CargosAutomaticosService;
import com.aljawas.backend.payments.service.TesoreriaService;
import com.aljawas.backend.shared.error.ApiException;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.core.Response;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Inventario de existencias del local.
 * <ul>
 *   <li>Un socio apunta lo que <b>gasta</b>: bajan las existencias y, si el producto tiene precio, se le carga.</li>
 *   <li>Lo que <b>repone</b> sube las existencias y anula su deuda de ese mismo producto, empezando por lo más
 *       antiguo. Lo repuesto de más solo suma existencias: ni deja saldo a favor ni compensa otros productos.</li>
 *   <li>Quien gestiona (tesorería y junta) lleva el catálogo, las compras del local y los recuentos.</li>
 * </ul>
 * Cada consumo tiene su propio cargo en tesorería ({@link CargosAutomaticosService}), que se rehace cuando cambia lo
 * que queda por reponer.
 */
@ApplicationScoped
public class InventarioService {

    /** Margen para que un socio deshaga lo que apuntó él mismo. */
    static final Duration PLAZO_DESHACER = Duration.ofHours(24);

    @Inject
    EntityManager em;

    @Inject
    CargosAutomaticosService cargos;

    @Inject
    TesoreriaService tesoreria;

    // ========== CATÁLOGO ==========

    public List<ProductoResponse> listar(Integer localId, Integer usuarioId, boolean incluirInactivos) {
        List<Producto> productos = em.createQuery("FROM Producto p WHERE p.localId = :l"
                + (incluirInactivos ? "" : " AND p.activo = true")
                + " ORDER BY lower(coalesce(p.grupo, '')), lower(p.nombre)", Producto.class)
            .setParameter("l", localId)
            .getResultList();
        Map<Integer, Object[]> mios = new HashMap<>();
        @SuppressWarnings("unchecked")
        List<Object[]> filas = em.createNativeQuery("SELECT producto_id, sum(pendiente), sum(pendiente * precio_unitario) "
                + "FROM movimientos_inventario WHERE local_id = :l AND usuario_id = :u AND tipo = 'CONSUMO' "
                + "AND anulado = false AND pendiente > 0 GROUP BY producto_id")
            .setParameter("l", localId).setParameter("u", usuarioId)
            .getResultList();
        filas.forEach(f -> mios.put(((Number) f[0]).intValue(), f));
        return productos.stream().map(p -> {
            Object[] m = mios.get(p.id);
            return aDto(p, m == null ? 0 : ((Number) m[1]).intValue(), m == null ? BigDecimal.ZERO : (BigDecimal) m[2]);
        }).toList();
    }

    @Transactional
    public ProductoResponse crear(Integer localId, Integer autorId, ProductoRequest req) {
        Producto p = new Producto();
        p.localId = localId;
        aplicar(p, req);
        verificarNombreLibre(localId, p.nombre, null);
        em.persist(p);
        em.flush();
        int inicial = req.stockInicial() == null ? 0 : req.stockInicial();
        if (inicial > 0) {
            apuntar(p, Tipo.RECUENTO, inicial, inicial, null, autorId, "Existencias iniciales");
        }
        return aDto(p, 0, BigDecimal.ZERO);
    }

    @Transactional
    public ProductoResponse actualizar(Integer localId, Integer id, ProductoRequest req) {
        Producto p = bloquear(localId, id);
        aplicar(p, req);
        verificarNombreLibre(localId, p.nombre, id);
        if (req.activo() != null) {
            p.activo = req.activo();
        }
        // El precio nuevo vale para lo que se gaste a partir de ahora; lo ya gastado conserva el suyo
        return aDto(p, 0, BigDecimal.ZERO);
    }

    /** Solo si no tiene historial; si lo tiene, se desactiva. */
    @Transactional
    public void borrar(Integer localId, Integer id) {
        Producto p = bloquear(localId, id);
        long usos = em.createQuery("SELECT count(m) FROM MovimientoInventario m WHERE m.productoId = :p "
                + "AND NOT (m.tipo = :r AND m.nota = 'Existencias iniciales')", Long.class)
            .setParameter("p", id).setParameter("r", Tipo.RECUENTO)
            .getSingleResult();
        if (usos > 0) {
            throw new ApiException(Response.Status.CONFLICT, "CON_HISTORIAL",
                "Este producto ya tiene movimientos: desactívalo para que no se use más");
        }
        em.remove(p);
    }

    // ========== GASTAR Y REPONER ==========

    @Transactional
    public MovimientoInventarioResponse consumir(Integer localId, Integer autorId, Integer usuarioId, Integer productoId,
                                                 CantidadRequest req) {
        Producto p = bloquearActivo(localId, productoId);
        verificarSocio(localId, usuarioId);
        MovimientoInventario m = apuntar(p, Tipo.CONSUMO, req.cantidad(), -req.cantidad(), usuarioId, autorId, req.nota());
        if (p.precio != null) {
            m.precioUnitario = p.precio;
            m.pendiente = req.cantidad();
            sincronizarCargo(m, p, "Consumo de existencias");
        }
        return aDto(m, p, 0, autorId, true);
    }

    @Transactional
    public MovimientoInventarioResponse reponer(Integer localId, Integer autorId, Integer usuarioId, Integer productoId,
                                                CantidadRequest req) {
        Producto p = bloquearActivo(localId, productoId);
        verificarSocio(localId, usuarioId);
        MovimientoInventario r = apuntar(p, Tipo.REPOSICION, req.cantidad(), req.cantidad(), usuarioId, autorId, req.nota());
        int restante = req.cantidad();
        for (MovimientoInventario c : consumosSinReponer(usuarioId, productoId)) {
            if (restante == 0) {
                break;
            }
            int unidades = Math.min(restante, c.pendiente);
            c.pendiente -= unidades;
            restante -= unidades;
            em.createNativeQuery("INSERT INTO reposiciones_inventario (reposicion_id, consumo_id, unidades) VALUES (:r, :c, :u)")
                .setParameter("r", r.id).setParameter("c", c.id).setParameter("u", unidades)
                .executeUpdate();
            sincronizarCargo(c, p, "Repuesto");
        }
        return aDto(r, p, req.cantidad() - restante, autorId, true);
    }

    // ========== COMPRAS Y RECUENTOS ==========

    @Transactional
    public MovimientoInventarioResponse comprar(Integer localId, Integer autorId, Integer productoId, CompraRequest req) {
        Producto p = bloquear(localId, productoId);
        MovimientoInventario m = apuntar(p, Tipo.COMPRA, req.cantidad(), req.cantidad(), null, autorId, req.nota());
        if (req.importe() != null) {
            if (req.cuentaId() == null || req.categoriaId() == null) {
                throw invalido("Para apuntar el gasto, indica la cuenta y la categoría");
            }
            LocalDate fecha = req.fecha() == null ? LocalDate.now() : req.fecha();
            m.movimientoTesoreriaId = tesoreria.registrar(localId, autorId, new MovimientoRequest("GASTO", fecha,
                "Compra · " + req.cantidad() + " × " + p.nombre, req.nota(), req.importe(), req.categoriaId(),
                req.cuentaId(), null, null, null)).id();
        }
        return aDto(m, p, 0, autorId, true);
    }

    @Transactional
    public MovimientoInventarioResponse recontar(Integer localId, Integer autorId, Integer productoId, RecuentoRequest req) {
        Producto p = bloquear(localId, productoId);
        MovimientoInventario m = apuntar(p, Tipo.RECUENTO, req.stock(), req.stock() - p.stock, null, autorId, req.nota());
        return aDto(m, p, 0, autorId, true);
    }

    // ========== DESHACER ==========

    /**
     * El socio puede deshacer lo que apuntó él mismo en las últimas 24 horas; quien gestiona, cualquier consumo,
     * reposición o compra. Los recuentos no se deshacen: se hace otro.
     */
    @Transactional
    public MovimientoInventarioResponse anular(Integer localId, Integer actorId, boolean gestiona, Integer id) {
        MovimientoInventario m = em.find(MovimientoInventario.class, id, LockModeType.PESSIMISTIC_WRITE);
        if (m == null || !m.localId.equals(localId)) {
            throw noEncontrado("Movimiento");
        }
        if (m.anulado) {
            throw new ApiException(Response.Status.CONFLICT, "YA_ANULADO", "Ya está deshecho");
        }
        if (m.tipo == Tipo.CONSUMO && m.precioUnitario != null && m.pendiente < m.cantidad) {
            throw new ApiException(Response.Status.CONFLICT, "YA_REPUESTO",
                "Ya se ha repuesto en parte: deshaz antes la reposición");
        }
        if (!deshacible(m, actorId, gestiona)) {
            throw new ApiException(Response.Status.FORBIDDEN, "NO_DESHACIBLE",
                m.tipo == Tipo.RECUENTO ? "Un recuento no se deshace: haz otro recuento"
                    : "Solo puedes deshacer lo tuyo de las últimas 24 horas. Habla con el tesorero");
        }
        Producto p = bloquear(localId, m.productoId);
        switch (m.tipo) {
            case CONSUMO -> {
                m.pendiente = 0;
                sincronizarCargo(m, p, "Consumo deshecho");
            }
            case REPOSICION -> {
                @SuppressWarnings("unchecked")
                List<Object[]> cubiertos = em.createNativeQuery(
                        "SELECT consumo_id, unidades FROM reposiciones_inventario WHERE reposicion_id = :r")
                    .setParameter("r", m.id).getResultList();
                for (Object[] f : cubiertos) {
                    MovimientoInventario c = em.find(MovimientoInventario.class, ((Number) f[0]).intValue(),
                        LockModeType.PESSIMISTIC_WRITE);
                    if (!c.anulado) {
                        c.pendiente += ((Number) f[1]).intValue();
                        sincronizarCargo(c, p, "Reposición deshecha");
                    }
                }
                em.createNativeQuery("DELETE FROM reposiciones_inventario WHERE reposicion_id = :r")
                    .setParameter("r", m.id).executeUpdate();
            }
            case COMPRA -> {
                if (m.movimientoTesoreriaId != null && !anuladoEnTesoreria(m.movimientoTesoreriaId)) {
                    tesoreria.anular(localId, m.movimientoTesoreriaId, actorId, "Compra de existencias deshecha");
                }
            }
            case RECUENTO -> throw new IllegalStateException();
        }
        p.stock -= m.variacion;
        m.anulado = true;
        m.anuladoPor = actorId;
        m.fechaAnulacion = LocalDateTime.now();
        return aDto(m, p, 0, actorId, false);
    }

    // ========== CONSULTAS ==========

    /** Historial, lo más reciente primero. Sin {@code gestiona}, solo lo del propio socio. */
    public List<MovimientoInventarioResponse> historial(Integer localId, Integer actorId, boolean gestiona,
                                                        Integer productoId, Integer usuarioId, int pagina, int tamano) {
        StringBuilder jpql = new StringBuilder("FROM MovimientoInventario m WHERE m.localId = :l");
        Map<String, Object> params = new HashMap<>(Map.of("l", localId));
        Integer usuario = gestiona ? usuarioId : actorId;
        if (usuario != null) {
            jpql.append(" AND m.usuarioId = :u");
            params.put("u", usuario);
        }
        if (productoId != null) {
            jpql.append(" AND m.productoId = :p");
            params.put("p", productoId);
        }
        var q = em.createQuery(jpql.append(" ORDER BY m.fecha DESC, m.id DESC").toString(), MovimientoInventario.class);
        params.forEach(q::setParameter);
        List<MovimientoInventario> movs = q.setFirstResult(Math.max(pagina, 0) * tamano).setMaxResults(tamano).getResultList();
        Map<Integer, Producto> productos = new HashMap<>();
        List<MovimientoInventarioResponse> out = new ArrayList<>();
        for (MovimientoInventario m : movs) {
            Producto p = productos.computeIfAbsent(m.productoId, k -> em.find(Producto.class, k));
            int cubiertas = m.tipo == Tipo.REPOSICION ? cubiertas(m.id) : 0;
            out.add(aDto(m, p, cubiertas, actorId, gestiona));
        }
        return out;
    }

    /** Lo que hay sin reponer, por socio y producto. Con {@code usuarioId} nulo, de todos los socios. */
    public List<PendienteResponse> pendientes(Integer localId, Integer usuarioId) {
        @SuppressWarnings("unchecked")
        List<Object[]> filas = em.createNativeQuery("SELECT m.usuario_id, u.nombre, p.id, p.nombre, p.unidad, "
                + "sum(m.pendiente), sum(m.pendiente * m.precio_unitario) "
                + "FROM movimientos_inventario m JOIN productos_inventario p ON p.id = m.producto_id "
                + "JOIN usuarios u ON u.id = m.usuario_id "
                + "WHERE m.local_id = :l AND m.tipo = 'CONSUMO' AND m.anulado = false AND m.pendiente > 0 "
                + "AND (CAST(:u AS INTEGER) IS NULL OR m.usuario_id = CAST(:u AS INTEGER)) "
                + "GROUP BY m.usuario_id, u.nombre, p.id, p.nombre, p.unidad ORDER BY u.nombre, p.nombre")
            .setParameter("l", localId).setParameter("u", usuarioId)
            .getResultList();
        return filas.stream().map(f -> new PendienteResponse(((Number) f[0]).intValue(), (String) f[1],
            ((Number) f[2]).intValue(), (String) f[3], (String) f[4], ((Number) f[5]).intValue(), (BigDecimal) f[6]))
            .toList();
    }

    // ========== AUXILIARES ==========

    private MovimientoInventario apuntar(Producto p, Tipo tipo, int cantidad, int variacion, Integer usuarioId,
                                         Integer autorId, String nota) {
        p.stock += variacion;
        MovimientoInventario m = new MovimientoInventario();
        m.localId = p.localId;
        m.productoId = p.id;
        m.tipo = tipo;
        m.cantidad = cantidad;
        m.variacion = variacion;
        m.stockResultante = p.stock;
        m.usuarioId = usuarioId;
        m.registradoPor = autorId;
        m.fecha = LocalDateTime.now();
        m.nota = vacioANull(nota);
        em.persist(m);
        em.flush();
        return m;
    }

    private void sincronizarCargo(MovimientoInventario c, Producto p, String motivo) {
        if (c.precioUnitario == null) {
            return;
        }
        String concepto = "Consumo · " + c.pendiente + " × " + p.nombre
            + (c.pendiente < c.cantidad ? " (repuestas " + (c.cantidad - c.pendiente) + " de " + c.cantidad + ")" : "");
        cargos.sincronizar(Movimiento.ORIGEN_INVENTARIO, c.id, CategoriaContable.CONSUMICIONES, c.localId, c.usuarioId,
            c.fecha.toLocalDate(), concepto, c.precioUnitario.multiply(BigDecimal.valueOf(c.pendiente)), motivo);
    }

    private List<MovimientoInventario> consumosSinReponer(Integer usuarioId, Integer productoId) {
        return em.createQuery("FROM MovimientoInventario m WHERE m.usuarioId = :u AND m.productoId = :p "
                + "AND m.tipo = :t AND m.anulado = false AND m.pendiente > 0 ORDER BY m.fecha, m.id",
                MovimientoInventario.class)
            .setParameter("u", usuarioId).setParameter("p", productoId).setParameter("t", Tipo.CONSUMO)
            .setLockMode(LockModeType.PESSIMISTIC_WRITE)
            .getResultList();
    }

    private int cubiertas(Integer reposicionId) {
        Number n = (Number) em.createNativeQuery(
                "SELECT coalesce(sum(unidades), 0) FROM reposiciones_inventario WHERE reposicion_id = :r")
            .setParameter("r", reposicionId).getSingleResult();
        return n.intValue();
    }

    private boolean anuladoEnTesoreria(Integer movimientoId) {
        List<?> r = em.createNativeQuery("SELECT anulado FROM movimientos WHERE id = :id")
            .setParameter("id", movimientoId).getResultList();
        return r.isEmpty() || Boolean.TRUE.equals(r.getFirst());
    }

    static boolean deshacible(MovimientoInventario m, Integer actorId, boolean gestiona) {
        if (m.anulado || m.tipo == Tipo.RECUENTO) {
            return false;
        }
        // Un consumo ya repuesto en parte no se deshace: antes hay que deshacer la reposición
        if (m.tipo == Tipo.CONSUMO && m.precioUnitario != null && m.pendiente < m.cantidad) {
            return false;
        }
        if (gestiona) {
            return true;
        }
        return (m.tipo == Tipo.CONSUMO || m.tipo == Tipo.REPOSICION) && actorId.equals(m.usuarioId)
            && m.fecha.isAfter(LocalDateTime.now().minus(PLAZO_DESHACER));
    }

    private void aplicar(Producto p, ProductoRequest req) {
        p.nombre = req.nombre().trim();
        p.unidad = req.unidad() == null || req.unidad().isBlank() ? "unidad" : req.unidad().trim();
        p.grupo = vacioANull(req.grupo());
        p.precio = req.precio();
        p.stockMinimo = req.stockMinimo();
    }

    private void verificarNombreLibre(Integer localId, String nombre, Integer excepto) {
        long n = em.createQuery("SELECT count(p) FROM Producto p WHERE p.localId = :l AND lower(p.nombre) = lower(:n) "
                + "AND p.id <> :id", Long.class)
            .setParameter("l", localId).setParameter("n", nombre).setParameter("id", excepto == null ? -1 : excepto)
            .getSingleResult();
        if (n > 0) {
            throw new ApiException(Response.Status.CONFLICT, "NOMBRE_REPETIDO", "Ya hay un producto con ese nombre");
        }
    }

    private void verificarSocio(Integer localId, Integer usuarioId) {
        List<?> r = em.createNativeQuery("SELECT 1 FROM usuarios WHERE id = :u AND local_id = :l AND activo = true")
            .setParameter("u", usuarioId).setParameter("l", localId).getResultList();
        if (r.isEmpty()) {
            throw noEncontrado("Socio");
        }
    }

    private Producto bloquear(Integer localId, Integer id) {
        Producto p = id == null ? null : em.find(Producto.class, id, LockModeType.PESSIMISTIC_WRITE);
        if (p == null || !p.localId.equals(localId)) {
            throw noEncontrado("Producto");
        }
        return p;
    }

    private Producto bloquearActivo(Integer localId, Integer id) {
        Producto p = bloquear(localId, id);
        if (!p.activo) {
            throw new ApiException(Response.Status.CONFLICT, "PRODUCTO_INACTIVO", "Este producto ya no se usa");
        }
        return p;
    }

    private ProductoResponse aDto(Producto p, int miPendiente, BigDecimal miDeuda) {
        boolean bajo = p.stockMinimo != null && p.stock <= p.stockMinimo;
        return new ProductoResponse(p.id, p.nombre, p.unidad, p.grupo, p.precio, p.stock, p.stockMinimo, p.activo,
            bajo, miPendiente, miDeuda);
    }

    private MovimientoInventarioResponse aDto(MovimientoInventario m, Producto p, int cubiertas, Integer actorId,
                                              boolean gestiona) {
        BigDecimal importe = m.precioUnitario == null ? null : m.precioUnitario.multiply(BigDecimal.valueOf(m.pendiente));
        return new MovimientoInventarioResponse(m.id, m.productoId, p.nombre, p.unidad, m.tipo.name(), m.cantidad,
            m.variacion, m.stockResultante, m.usuarioId, nombre(m.usuarioId), nombre(m.registradoPor), m.fecha,
            m.precioUnitario, m.pendiente, importe, cubiertas, m.nota, m.anulado, m.movimientoTesoreriaId,
            deshacible(m, actorId, gestiona));
    }

    private String nombre(Integer usuarioId) {
        if (usuarioId == null) {
            return null;
        }
        List<?> r = em.createNativeQuery("SELECT nombre FROM usuarios WHERE id = :u").setParameter("u", usuarioId)
            .getResultList();
        return r.isEmpty() ? null : (String) r.getFirst();
    }

    private static String vacioANull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private static ApiException noEncontrado(String que) {
        return new ApiException(Response.Status.NOT_FOUND, "NO_ENCONTRADO", que + " no encontrado");
    }

    private static ApiException invalido(String mensaje) {
        return new ApiException(Response.Status.BAD_REQUEST, "DATOS_INVALIDOS", mensaje);
    }
}
