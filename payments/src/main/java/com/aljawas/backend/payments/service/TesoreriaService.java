package com.aljawas.backend.payments.service;

import com.aljawas.backend.adjuntos.service.AdjuntosService;
import com.aljawas.backend.payments.dto.AprobarGastoRequest;
import com.aljawas.backend.payments.dto.CargoMasivoRequest;
import com.aljawas.backend.payments.dto.CargoMasivoResponse;
import com.aljawas.backend.payments.dto.CategoriaRequest;
import com.aljawas.backend.payments.dto.CategoriaResponse;
import com.aljawas.backend.payments.dto.CuentaRequest;
import com.aljawas.backend.payments.dto.CuentaResponse;
import com.aljawas.backend.payments.dto.GastoSocioRequest;
import com.aljawas.backend.payments.dto.MovimientoRequest;
import com.aljawas.backend.payments.dto.MovimientoResponse;
import com.aljawas.backend.payments.dto.ResumenResponse;
import com.aljawas.backend.payments.dto.SocioSaldoResponse;
import com.aljawas.backend.payments.model.CategoriaContable;
import com.aljawas.backend.payments.model.CuentaTesoreria;
import com.aljawas.backend.payments.model.Movimiento;
import com.aljawas.backend.payments.model.Movimiento.Estado;
import com.aljawas.backend.payments.model.Movimiento.Tipo;
import com.aljawas.backend.shared.paginacion.ConsultaPaginada;
import com.aljawas.backend.shared.paginacion.Pagina;
import com.aljawas.backend.shared.paginacion.PeticionPagina;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.core.Response;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.time.YearMonth;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * Libro de tesorería del local: cuentas de dinero, categorías, movimientos y la cuenta de cada socio.
 * El saldo de un socio es positivo cuando debe dinero a la asociación.
 */
@ApplicationScoped
public class TesoreriaService {

    /** Cómo cambia la deuda del socio cada movimiento (SQL; alias m). */
    static final String EFECTO_SOCIO = "CASE WHEN m.tipo IN ('CARGO', 'PAGO_SOCIO') THEN m.importe "
        + "WHEN m.tipo IN ('COBRO', 'ABONO') THEN -m.importe "
        + "WHEN m.tipo = 'GASTO_SOCIO' AND m.estado = 'CONFIRMADO' THEN -m.importe ELSE 0 END";

    /** Nombre visible de un socio (SQL; alias u). */
    static final String NOMBRE_SOCIO = "u.nombre";

    private static final Set<Tipo> CON_CUENTA = EnumSet.of(Tipo.INGRESO, Tipo.GASTO, Tipo.TRASPASO, Tipo.COBRO, Tipo.PAGO_SOCIO);
    private static final Set<Tipo> CON_CATEGORIA = EnumSet.of(Tipo.INGRESO, Tipo.GASTO, Tipo.CARGO, Tipo.ABONO,
        Tipo.GASTO_SOCIO);
    private static final Set<Tipo> CON_SOCIO = EnumSet.of(Tipo.CARGO, Tipo.ABONO, Tipo.COBRO, Tipo.GASTO_SOCIO,
        Tipo.PAGO_SOCIO);
    /** Importe de un movimiento en el resultado de su categoría (SQL; alias m): el abono resta. */
    static final String IMPORTE_RESULTADO = "CASE WHEN m.tipo = 'ABONO' THEN -m.importe ELSE m.importe END";

    /**
     * Lo que cuenta para el resultado, con su fecha de devengo (parámetro {@code :l}): los movimientos confirmados con
     * categoría, salvo que un gasto que paga un pago pendiente cuenta en la fecha en que tocaba; y los pagos pendientes
     * aún sin pagar, como gasto de su fecha. Así el alquiler de diciembre es gasto de diciembre aunque se pague en enero.
     */
    static final String DEVENGOS = "(SELECT m.categoria_id, m.tipo, m.importe, COALESCE(p.fecha, m.fecha) AS fecha "
        + "  FROM movimientos m LEFT JOIN pagos_pendientes p ON p.movimiento_id = m.id AND p.estado = 'PAGADO' "
        + "  WHERE m.local_id = :l AND NOT m.anulado AND m.estado = 'CONFIRMADO' AND m.categoria_id IS NOT NULL "
        + " UNION ALL "
        + " SELECT p.categoria_id, 'GASTO', p.importe, p.fecha FROM pagos_pendientes p "
        + "  WHERE p.local_id = :l AND p.estado = 'PENDIENTE')";

    @PersistenceContext
    EntityManager em;

    @Inject
    AdjuntosService adjuntos;

    // ========== CUENTAS ==========

    public List<CuentaResponse> cuentas(Integer localId) {
        Map<Integer, BigDecimal> saldos = saldosCuentas(localId);
        return em.createQuery("FROM CuentaTesoreria c WHERE c.localId = :l ORDER BY c.activa DESC, c.orden, c.nombre",
                CuentaTesoreria.class)
            .setParameter("l", localId)
            .getResultStream()
            .map(c -> aDto(c, saldos.getOrDefault(c.getId(), c.getSaldoInicial())))
            .toList();
    }

    /** Todo local nace con su caja de efectivo. Debe llamarse en la transacción del alta del local. */
    @Transactional
    public void crearCajaInicial(Integer localId) {
        CuentaTesoreria caja = new CuentaTesoreria();
        caja.setLocalId(localId);
        caja.setNombre("Caja");
        caja.setTipo(CuentaTesoreria.Tipo.CAJA.name());
        em.persist(caja);
    }

    @Transactional
    public CuentaResponse crearCuenta(Integer localId, CuentaRequest req) {
        CuentaTesoreria c = new CuentaTesoreria();
        c.setLocalId(localId);
        aplicar(c, req);
        verificarNombreCuenta(localId, c.getNombre(), null);
        em.persist(c);
        em.flush();
        return aDto(c, c.getSaldoInicial());
    }

    @Transactional
    public CuentaResponse actualizarCuenta(Integer localId, Integer id, CuentaRequest req) {
        CuentaTesoreria c = cuenta(localId, id);
        boolean desactivar = Boolean.FALSE.equals(req.activa()) && c.getActiva();
        aplicar(c, req);
        verificarNombreCuenta(localId, c.getNombre(), id);
        em.flush();
        BigDecimal saldo = saldosCuentas(localId).get(id);
        if (desactivar && saldo.signum() != 0) {
            throw new TesoreriaException(Response.Status.CONFLICT, "CUENTA_CON_SALDO",
                "Solo se puede cerrar una cuenta sin dinero; traspasa antes su saldo");
        }
        return aDto(c, saldo);
    }

    private void aplicar(CuentaTesoreria c, CuentaRequest req) {
        c.setNombre(req.nombre().trim());
        c.setTipo(enumValido(CuentaTesoreria.Tipo.class, req.tipo(), "Tipo de cuenta no válido").name());
        if (req.saldoInicial() != null) {
            c.setSaldoInicial(req.saldoInicial());
        }
        if (req.activa() != null) {
            c.setActiva(req.activa());
        }
        if (req.orden() != null) {
            c.setOrden(req.orden());
        }
    }

    private void verificarNombreCuenta(Integer localId, String nombre, Integer excluir) {
        boolean repetido = em.createQuery("SELECT COUNT(c) FROM CuentaTesoreria c WHERE c.localId = :l "
                + "AND lower(c.nombre) = :n AND c.id <> :id", Long.class)
            .setParameter("l", localId).setParameter("n", nombre.toLowerCase(Locale.ROOT))
            .setParameter("id", excluir == null ? -1 : excluir)
            .getSingleResult() > 0;
        if (repetido) {
            throw new TesoreriaException(Response.Status.CONFLICT, "CUENTA_DUPLICADA", "Ya hay una cuenta con ese nombre");
        }
    }

    CuentaTesoreria cuenta(Integer localId, Integer id) {
        CuentaTesoreria c = id == null ? null : em.find(CuentaTesoreria.class, id);
        if (c == null || !c.getLocalId().equals(localId)) {
            throw TesoreriaException.noEncontrado("Cuenta");
        }
        return c;
    }

    @SuppressWarnings("unchecked")
    Map<Integer, BigDecimal> saldosCuentas(Integer localId) {
        Map<Integer, BigDecimal> saldos = new HashMap<>();
        List<Object[]> filas = em.createNativeQuery("SELECT c.id, c.saldo_inicial "
                + "+ COALESCE((SELECT SUM(CASE WHEN m.tipo IN ('INGRESO', 'COBRO') THEN m.importe ELSE -m.importe END) "
                + "  FROM movimientos m WHERE m.cuenta_id = c.id AND NOT m.anulado), 0) "
                + "+ COALESCE((SELECT SUM(m.importe) FROM movimientos m WHERE m.cuenta_destino_id = c.id AND NOT m.anulado), 0) "
                + "FROM cuentas_tesoreria c WHERE c.local_id = :l")
            .setParameter("l", localId)
            .getResultList();
        filas.forEach(f -> saldos.put(((Number) f[0]).intValue(), (BigDecimal) f[1]));
        return saldos;
    }

    private static CuentaResponse aDto(CuentaTesoreria c, BigDecimal saldo) {
        return new CuentaResponse(c.getId(), c.getNombre(), c.getTipo(), c.getSaldoInicial(), saldo, c.getActiva(), c.getOrden());
    }

    // ========== CATEGORÍAS ==========

    public List<CategoriaResponse> categorias(Integer localId) {
        return em.createQuery("FROM CategoriaContable c WHERE c.localId IS NULL OR c.localId = :l "
                + "ORDER BY c.tipo DESC, c.orden, c.nombre", CategoriaContable.class)
            .setParameter("l", localId)
            .getResultStream()
            .map(c -> new CategoriaResponse(c.getId(), c.getCodigo(), c.getNombre(), c.getTipo(), c.getActiva(),
                c.getLocalId() != null))
            .toList();
    }

    @Transactional
    public CategoriaResponse crearCategoria(Integer localId, CategoriaRequest req) {
        CategoriaContable c = new CategoriaContable();
        c.setLocalId(localId);
        c.setNombre(req.nombre().trim());
        c.setTipo(enumValido(CategoriaContable.Tipo.class, req.tipo(), "Tipo de categoría no válido").name());
        c.setOrden(80);
        if (req.activa() != null) {
            c.setActiva(req.activa());
        }
        em.persist(c);
        em.flush();
        return new CategoriaResponse(c.getId(), null, c.getNombre(), c.getTipo(), c.getActiva(), true);
    }

    /** Solo las categorías propias del local; el tipo no cambia para no descuadrar lo ya apuntado. */
    @Transactional
    public CategoriaResponse actualizarCategoria(Integer localId, Integer id, CategoriaRequest req) {
        CategoriaContable c = categoria(localId, id);
        if (c.getLocalId() == null) {
            throw new TesoreriaException(Response.Status.CONFLICT, "CATEGORIA_COMUN",
                "Las categorías comunes no se pueden modificar");
        }
        c.setNombre(req.nombre().trim());
        if (req.activa() != null) {
            c.setActiva(req.activa());
        }
        return new CategoriaResponse(c.getId(), null, c.getNombre(), c.getTipo(), c.getActiva(), true);
    }

    CategoriaContable categoria(Integer localId, Integer id) {
        CategoriaContable c = id == null ? null : em.find(CategoriaContable.class, id);
        if (c == null || (c.getLocalId() != null && !c.getLocalId().equals(localId))) {
            throw TesoreriaException.noEncontrado("Categoría");
        }
        return c;
    }

    /** Un cargo a un socio con la categoría Cuotas es la cuota de su mes. */
    private boolean esCuota(Movimiento m) {
        return Tipo.CARGO.name().equals(m.getTipo()) && m.getUsuarioId() != null
            && Objects.equals(m.getCategoriaId(), categoriaDeSistema(CategoriaContable.CUOTAS));
    }

    private boolean tieneCuotaVigente(Integer localId, Integer usuarioId, String periodo) {
        return !em.createQuery("SELECT m.id FROM Movimiento m WHERE m.localId = :l AND m.usuarioId = :u "
                + "AND m.origen = :o AND m.origenRef = :p AND m.anulado = false", Integer.class)
            .setParameter("l", localId)
            .setParameter("u", usuarioId)
            .setParameter("o", Movimiento.ORIGEN_CUOTA)
            .setParameter("p", periodo)
            .setMaxResults(1)
            .getResultList().isEmpty();
    }

    Integer categoriaDeSistema(String codigo) {
        return em.createQuery("SELECT c.id FROM CategoriaContable c WHERE c.codigo = :c", Integer.class)
            .setParameter("c", codigo)
            .getSingleResult();
    }

    // ========== MOVIMIENTOS ==========

    /** Apunte manual del tesorero; ya cuenta en saldos y resultado. */
    @Transactional
    public MovimientoResponse registrar(Integer localId, Integer autorId, MovimientoRequest req) {
        Tipo tipo = enumValido(Tipo.class, req.tipo(), "Tipo de movimiento no válido");
        Movimiento m = new Movimiento();
        m.setLocalId(localId);
        m.setTipo(tipo);
        m.setFecha(req.fecha());
        m.setConcepto(req.concepto().trim());
        m.setNotas(vacioANull(req.notas()));
        m.setImporte(req.importe());
        m.setAdjuntoId(justificante(localId, req.adjuntoId(), null));
        m.setRegistradoPor(autorId);
        if (CON_CUENTA.contains(tipo)) {
            m.setCuentaId(cuentaUtilizable(localId, req.cuentaId()).getId());
        }
        if (tipo == Tipo.TRASPASO) {
            if (Objects.equals(req.cuentaId(), req.cuentaDestinoId())) {
                throw TesoreriaException.invalido("Las cuentas de origen y destino deben ser distintas");
            }
            m.setCuentaDestinoId(cuentaUtilizable(localId, req.cuentaDestinoId()).getId());
        }
        if (CON_CATEGORIA.contains(tipo)) {
            Integer categoriaId = req.categoriaId() == null && (tipo == Tipo.CARGO || tipo == Tipo.ABONO)
                ? categoriaDeSistema(CategoriaContable.APORTACIONES) : req.categoriaId();
            m.setCategoriaId(categoriaUtilizable(localId, categoriaId, tipo).getId());
        }
        if (CON_SOCIO.contains(tipo)) {
            verificarSocio(localId, req.usuarioId());
            m.setUsuarioId(req.usuarioId());
        }
        if (esCuota(m)) {
            String periodo = YearMonth.from(m.getFecha()).toString();
            if (tieneCuotaVigente(localId, m.getUsuarioId(), periodo)) {
                throw new TesoreriaException(Response.Status.CONFLICT, "CUOTA_DUPLICADA",
                    "Este socio ya tiene la " + CuotasService.concepto(YearMonth.from(m.getFecha())).toLowerCase(Locale.ROOT)
                        + ". Si está mal, anúlala antes");
            }
            m.setOrigen(Movimiento.ORIGEN_CUOTA);
            m.setOrigenRef(periodo);
        }
        em.persist(m);
        em.flush();
        return aDto(m);
    }

    /** El socio comunica un gasto que adelantó; queda pendiente de aprobación. */
    @Transactional
    public MovimientoResponse registrarGastoSocio(Integer localId, Integer socioId, GastoSocioRequest req) {
        Movimiento m = new Movimiento();
        m.setLocalId(localId);
        m.setTipo(Tipo.GASTO_SOCIO);
        m.setEstado(Estado.PENDIENTE);
        m.setFecha(req.fecha());
        m.setConcepto(req.concepto().trim());
        m.setNotas(vacioANull(req.notas()));
        m.setImporte(req.importe());
        m.setAdjuntoId(justificante(localId, req.adjuntoId(), socioId));
        m.setUsuarioId(socioId);
        m.setRegistradoPor(socioId);
        if (req.categoriaId() != null) {
            m.setCategoriaId(categoriaUtilizable(localId, req.categoriaId(), Tipo.GASTO_SOCIO).getId());
        }
        em.persist(m);
        em.flush();
        return aDto(m);
    }

    /** Un pago puntual (lotería, derrama...) cargado a varios socios a la vez. */
    @Transactional
    public CargoMasivoResponse cargarASocios(Integer localId, Integer autorId, CargoMasivoRequest req) {
        return aVariosSocios(localId, autorId, req, Tipo.CARGO);
    }

    /** Abono a varios socios a la vez (p. ej. lo que sobró de una derrama). */
    @Transactional
    public CargoMasivoResponse abonarASocios(Integer localId, Integer autorId, CargoMasivoRequest req) {
        return aVariosSocios(localId, autorId, req, Tipo.ABONO);
    }

    private CargoMasivoResponse aVariosSocios(Integer localId, Integer autorId, CargoMasivoRequest req, Tipo tipo) {
        Integer categoriaId = categoriaUtilizable(localId, req.categoriaId() == null
            ? categoriaDeSistema(CategoriaContable.APORTACIONES) : req.categoriaId(), tipo).getId();
        List<Integer> socios;
        if (req.usuarioIds() == null || req.usuarioIds().isEmpty()) {
            socios = em.createQuery("SELECT u.id FROM Usuario u WHERE u.localId = :l AND u.activo = true "
                    + "AND (u.esGod IS NULL OR u.esGod = false)", Integer.class)
                .setParameter("l", localId)
                .getResultList();
        } else {
            socios = new ArrayList<>(new HashSet<>(req.usuarioIds()));
            socios.forEach(id -> verificarSocio(localId, id));
        }
        if (socios.isEmpty()) {
            throw TesoreriaException.invalido(tipo == Tipo.CARGO ? "No hay socios a los que cargar"
                : "No hay socios a los que abonar");
        }
        String lote = UUID.randomUUID().toString();
        boolean cuota = tipo == Tipo.CARGO && categoriaId.equals(categoriaDeSistema(CategoriaContable.CUOTAS));
        String periodo = YearMonth.from(req.fecha()).toString();
        int creados = 0;
        for (Integer socio : socios) {
            // Una cuota cargada a varios cuenta como la cuota de ese mes: a quien ya la tenga no se le duplica
            if (cuota && tieneCuotaVigente(localId, socio, periodo)) {
                continue;
            }
            creados++;
            Movimiento m = new Movimiento();
            m.setLocalId(localId);
            m.setTipo(tipo);
            m.setFecha(req.fecha());
            m.setConcepto(req.concepto().trim());
            m.setNotas(vacioANull(req.notas()));
            m.setImporte(req.importe());
            m.setCategoriaId(categoriaId);
            m.setUsuarioId(socio);
            m.setLote(lote);
            m.setRegistradoPor(autorId);
            if (cuota) {
                m.setOrigen(Movimiento.ORIGEN_CUOTA);
                m.setOrigenRef(periodo);
            }
            em.persist(m);
        }
        return new CargoMasivoResponse(lote, creados);
    }

    /** Añade o cambia el justificante de un movimiento ya apuntado (solo documenta; no cambia importes). */
    @Transactional
    public MovimientoResponse adjuntar(Integer localId, Integer id, Integer adjuntoId) {
        Movimiento m = bloquear(localId, id);
        m.setAdjuntoId(justificante(localId, adjuntoId, null));
        return aDto(m);
    }

    private Integer justificante(Integer localId, Integer adjuntoId, Integer subidoPor) {
        if (adjuntoId != null) {
            adjuntos.verificarJustificante(adjuntoId, localId, subidoPor);
        }
        return adjuntoId;
    }

    @Transactional
    public MovimientoResponse anular(Integer localId, Integer id, Integer autorId, String motivo) {
        Movimiento m = bloquear(localId, id);
        if (m.getAnulado()) {
            throw new TesoreriaException(Response.Status.CONFLICT, "YA_ANULADO", "El movimiento ya está anulado");
        }
        m.anular(autorId, motivo.trim());
        // Si con él se pagó un pago pendiente (alquiler del mes...), la deuda vuelve a estar pendiente
        em.createNativeQuery("UPDATE pagos_pendientes SET estado = 'PENDIENTE', movimiento_id = NULL, resuelto_por = NULL, "
                + "fecha_resolucion = NULL WHERE movimiento_id = :m AND estado = 'PAGADO'")
            .setParameter("m", id).executeUpdate();
        return aDto(m);
    }

    /** El socio retira un gasto suyo que aún no se ha revisado. */
    @Transactional
    public void retirarGasto(Integer localId, Integer id, Integer socioId) {
        Movimiento m = bloquear(localId, id);
        if (m.tipo() != Tipo.GASTO_SOCIO || !socioId.equals(m.getUsuarioId())) {
            throw TesoreriaException.noEncontrado("Gasto");
        }
        verificarPendiente(m);
        m.anular(socioId, "Retirado por el socio");
    }

    @Transactional
    public MovimientoResponse aprobar(Integer localId, Integer id, Integer revisorId, AprobarGastoRequest req) {
        Movimiento m = bloquear(localId, id);
        verificarPendiente(m);
        m.setCategoriaId(categoriaUtilizable(localId, req.categoriaId(), Tipo.GASTO_SOCIO).getId());
        m.revisar(revisorId, Estado.CONFIRMADO, null);
        if (req.cuentaId() != null) {
            Movimiento pago = new Movimiento();
            pago.setLocalId(localId);
            pago.setTipo(Tipo.PAGO_SOCIO);
            pago.setFecha(LocalDate.now());
            pago.setConcepto(recortar("Reembolso: " + m.getConcepto()));
            pago.setImporte(m.getImporte());
            pago.setCuentaId(cuentaUtilizable(localId, req.cuentaId()).getId());
            pago.setUsuarioId(m.getUsuarioId());
            pago.setRegistradoPor(revisorId);
            em.persist(pago);
        }
        em.flush();
        return aDto(m);
    }

    @Transactional
    public MovimientoResponse rechazar(Integer localId, Integer id, Integer revisorId, String motivo) {
        Movimiento m = bloquear(localId, id);
        verificarPendiente(m);
        m.revisar(revisorId, Estado.RECHAZADO, motivo.trim());
        return aDto(m);
    }

    private static void verificarPendiente(Movimiento m) {
        if (m.tipo() != Tipo.GASTO_SOCIO || m.estado() != Estado.PENDIENTE || m.getAnulado()) {
            throw new TesoreriaException(Response.Status.CONFLICT, "NO_PENDIENTE", "Este gasto ya está revisado");
        }
    }

    public Movimiento movimiento(Integer localId, Integer id) {
        Movimiento m = id == null ? null : em.find(Movimiento.class, id);
        if (m == null || !m.getLocalId().equals(localId)) {
            throw TesoreriaException.noEncontrado("Movimiento");
        }
        return m;
    }

    private Movimiento bloquear(Integer localId, Integer id) {
        Movimiento m = movimiento(localId, id);
        // refresh y no lock: relee la fila, por si otra petición la ha cambiado mientras se esperaba el bloqueo
        em.refresh(m, LockModeType.PESSIMISTIC_WRITE);
        return m;
    }

    public Pagina<MovimientoResponse> movimientos(Integer localId, FiltroMovimientos f, PeticionPagina peticion) {
        StringBuilder desde = new StringBuilder("FROM Movimiento m WHERE m.localId = :l");
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("l", localId);
        if (f.desde() != null) {
            desde.append(" AND m.fecha >= :desde");
            params.put("desde", f.desde());
        }
        if (f.hasta() != null) {
            desde.append(" AND m.fecha <= :hasta");
            params.put("hasta", f.hasta());
        }
        if (f.tipo() != null) {
            desde.append(" AND m.tipo = :tipo");
            params.put("tipo", enumValido(Tipo.class, f.tipo(), "Tipo de movimiento no válido").name());
        }
        if (f.estado() != null) {
            desde.append(" AND m.estado = :estado");
            params.put("estado", enumValido(Estado.class, f.estado(), "Estado no válido").name());
        }
        if (f.cuentaId() != null) {
            desde.append(" AND (m.cuentaId = :cuenta OR m.cuentaDestinoId = :cuenta)");
            params.put("cuenta", f.cuentaId());
        }
        if (f.categoriaId() != null) {
            desde.append(" AND m.categoriaId = :categoria");
            params.put("categoria", f.categoriaId());
        }
        if (f.usuarioId() != null) {
            desde.append(" AND m.usuarioId = :usuario");
            params.put("usuario", f.usuarioId());
        }
        if (!f.incluirAnulados()) {
            desde.append(" AND m.anulado = false");
        }
        ConsultaPaginada<Movimiento> consulta = ConsultaPaginada.de(em, Movimiento.class, "m", desde.toString());
        params.forEach(consulta::param);
        Pagina<Movimiento> pagina = consulta.ordenadaPor("m.fecha DESC, m.id DESC").pagina(peticion);
        return new Pagina<>(aDtos(pagina.items()), pagina.total(), pagina.page(), pagina.pageSize());
    }

    CuentaTesoreria cuentaUtilizable(Integer localId, Integer id) {
        if (id == null) {
            throw TesoreriaException.invalido("Indica la cuenta");
        }
        CuentaTesoreria c = cuenta(localId, id);
        if (!c.getActiva()) {
            throw new TesoreriaException(Response.Status.CONFLICT, "CUENTA_CERRADA", "La cuenta «" + c.getNombre() + "» está cerrada");
        }
        return c;
    }

    CategoriaContable categoriaUtilizable(Integer localId, Integer id, Tipo tipo) {
        if (id == null) {
            throw TesoreriaException.invalido("Indica la categoría");
        }
        CategoriaContable c = categoria(localId, id);
        String esperado = tipo == Tipo.INGRESO || tipo == Tipo.CARGO || tipo == Tipo.ABONO ? "INGRESO" : "GASTO";
        if (!esperado.equals(c.getTipo())) {
            throw TesoreriaException.invalido("La categoría «" + c.getNombre() + "» no es de "
                + ("INGRESO".equals(esperado) ? "ingreso" : "gasto"));
        }
        if (!c.getActiva()) {
            throw TesoreriaException.invalido("La categoría «" + c.getNombre() + "» está desactivada");
        }
        return c;
    }

    void verificarSocio(Integer localId, Integer usuarioId) {
        boolean delLocal = usuarioId != null && em.createQuery("SELECT COUNT(u) FROM Usuario u WHERE u.id = :id "
                + "AND u.localId = :l", Long.class)
            .setParameter("id", usuarioId).setParameter("l", localId)
            .getSingleResult() > 0;
        if (!delLocal) {
            throw TesoreriaException.noEncontrado("Socio");
        }
    }

    // ========== SOCIOS ==========

    public BigDecimal saldoSocio(Integer localId, Integer usuarioId) {
        return (BigDecimal) em.createNativeQuery("SELECT COALESCE(SUM(" + EFECTO_SOCIO + "), 0) FROM movimientos m "
                + "WHERE m.local_id = :l AND m.usuario_id = :u AND NOT m.anulado")
            .setParameter("l", localId).setParameter("u", usuarioId)
            .getSingleResult();
    }

    public long gastosPendientes(Integer localId, Integer usuarioId) {
        var consulta = em.createNativeQuery("SELECT COUNT(*) FROM movimientos m WHERE m.local_id = :l "
                + "AND m.tipo = 'GASTO_SOCIO' AND m.estado = 'PENDIENTE' AND NOT m.anulado "
                + (usuarioId == null ? "" : "AND m.usuario_id = :u"))
            .setParameter("l", localId);
        if (usuarioId != null) {
            consulta.setParameter("u", usuarioId);
        }
        return ((Number) consulta.getSingleResult()).longValue();
    }

    /** Socios con su saldo, los que más deben primero. Los dados de baja solo si tienen saldo. */
    @SuppressWarnings("unchecked")
    public List<SocioSaldoResponse> socios(Integer localId, Integer soloUsuario) {
        var consulta = em.createNativeQuery("SELECT u.id, " + NOMBRE_SOCIO + ", "
                + "u.exento_cuota, u.activo, "
                + "COALESCE(SUM(" + EFECTO_SOCIO + ") FILTER (WHERE NOT m.anulado), 0) AS saldo, "
                + "COUNT(m.id) FILTER (WHERE m.tipo = 'GASTO_SOCIO' AND m.estado = 'PENDIENTE' AND NOT m.anulado) "
                + "FROM usuarios u LEFT JOIN movimientos m ON m.usuario_id = u.id AND m.local_id = u.local_id "
                + "WHERE u.local_id = :l AND NOT COALESCE(u.es_god, false) "
                + (soloUsuario == null ? "" : "AND u.id = :u ")
                + "GROUP BY u.id "
                + "HAVING u.activo OR COALESCE(SUM(" + EFECTO_SOCIO + ") FILTER (WHERE NOT m.anulado), 0) <> 0 "
                + (soloUsuario == null ? "" : "OR true ")
                + "ORDER BY saldo DESC, 2")
            .setParameter("l", localId);
        if (soloUsuario != null) {
            consulta.setParameter("u", soloUsuario);
        }
        List<Object[]> filas = consulta.getResultList();
        return filas.stream().map(f -> new SocioSaldoResponse(((Number) f[0]).intValue(), (String) f[1],
            (BigDecimal) f[4], (Boolean) f[2], (Boolean) f[3], ((Number) f[5]).longValue())).toList();
    }

    public SocioSaldoResponse socio(Integer localId, Integer usuarioId) {
        verificarSocio(localId, usuarioId);
        return socios(localId, usuarioId).getFirst();
    }

    @Transactional
    public void fijarExencion(Integer localId, Integer usuarioId, boolean exento) {
        verificarSocio(localId, usuarioId);
        em.createNativeQuery("UPDATE usuarios SET exento_cuota = :e WHERE id = :u")
            .setParameter("e", exento).setParameter("u", usuarioId)
            .executeUpdate();
    }

    public boolean exentoCuota(Integer usuarioId) {
        return Boolean.TRUE.equals(em.createNativeQuery("SELECT exento_cuota FROM usuarios WHERE id = :u")
            .setParameter("u", usuarioId).getSingleResult());
    }

    // ========== RESUMEN ==========

    @SuppressWarnings("unchecked")
    public ResumenResponse resumen(Integer localId, int anio, BigDecimal cuotaMensual) {
        List<CuentaResponse> cuentas = cuentas(localId);
        BigDecimal totalCuentas = cuentas.stream().map(CuentaResponse::saldo).reduce(BigDecimal.ZERO, BigDecimal::add);

        Object[] deudas = (Object[]) em.createNativeQuery("SELECT COALESCE(SUM(s) FILTER (WHERE s > 0), 0), "
                + "COALESCE(-SUM(s) FILTER (WHERE s < 0), 0) FROM (SELECT SUM(" + EFECTO_SOCIO + ") AS s "
                + "FROM movimientos m WHERE m.local_id = :l AND NOT m.anulado AND m.usuario_id IS NOT NULL "
                + "GROUP BY m.usuario_id) x")
            .setParameter("l", localId)
            .getSingleResult();

        List<Object[]> filas = em.createNativeQuery("SELECT c.id, c.nombre, c.tipo, SUM(" + IMPORTE_RESULTADO + ") "
                + "FROM " + DEVENGOS + " m JOIN categorias_contables c ON c.id = m.categoria_id "
                + "WHERE m.fecha BETWEEN :desde AND :hasta "
                + "GROUP BY c.id, c.nombre, c.tipo, c.orden ORDER BY c.tipo DESC, SUM(" + IMPORTE_RESULTADO + ") DESC")
            .setParameter("l", localId)
            .setParameter("desde", LocalDate.of(anio, 1, 1))
            .setParameter("hasta", LocalDate.of(anio, 12, 31))
            .getResultList();
        List<ResumenResponse.LineaCategoria> lineas = filas.stream()
            .map(f -> new ResumenResponse.LineaCategoria(((Number) f[0]).intValue(), (String) f[1], (String) f[2],
                (BigDecimal) f[3]))
            .toList();
        BigDecimal ingresos = suma(lineas, "INGRESO");
        BigDecimal gastos = suma(lineas, "GASTO");
        return new ResumenResponse(anio, cuentas, totalCuentas, (BigDecimal) deudas[0], (BigDecimal) deudas[1],
            gastosPendientes(localId, null), ingresos, gastos, ingresos.subtract(gastos), lineas, cuotaMensual);
    }

    private static BigDecimal suma(List<ResumenResponse.LineaCategoria> lineas, String tipo) {
        return lineas.stream().filter(l -> tipo.equals(l.tipo())).map(ResumenResponse.LineaCategoria::importe)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    // ========== CONVERSIÓN ==========

    public MovimientoResponse aDto(Movimiento m) {
        return aDtos(List.of(m)).getFirst();
    }

    public List<MovimientoResponse> aDtos(List<Movimiento> movimientos) {
        if (movimientos.isEmpty()) {
            return List.of();
        }
        Map<Integer, String> categorias = nombres("SELECT c.id, c.nombre FROM CategoriaContable c WHERE c.id IN :ids",
            movimientos.stream().map(Movimiento::getCategoriaId));
        Map<Integer, String> cuentas = nombres("SELECT c.id, c.nombre FROM CuentaTesoreria c WHERE c.id IN :ids",
            movimientos.stream().flatMap(m -> Stream.of(m.getCuentaId(), m.getCuentaDestinoId())));
        Map<Integer, String> usuarios = nombresSocios(movimientos.stream()
            .flatMap(m -> Stream.of(m.getUsuarioId(), m.getRegistradoPor(), m.getRevisadoPor(), m.getAnuladoPor())));
        return movimientos.stream().map(m -> new MovimientoResponse(m.getId(), m.getTipo(), m.getEstado(), m.getFecha(),
            m.getConcepto(), m.getNotas(), m.getImporte(), m.getCategoriaId(), categorias.get(m.getCategoriaId()),
            m.getCuentaId(), cuentas.get(m.getCuentaId()), m.getCuentaDestinoId(), cuentas.get(m.getCuentaDestinoId()),
            m.getUsuarioId(), usuarios.get(m.getUsuarioId()), m.getOrigen(), m.getLote(), m.getAdjuntoId(),
            usuarios.get(m.getRegistradoPor()), m.getFechaRegistro(), usuarios.get(m.getRevisadoPor()),
            m.getFechaRevision(), m.getMotivoRechazo(), m.getAnulado(), usuarios.get(m.getAnuladoPor()),
            m.getFechaAnulacion(), m.getMotivoAnulacion(), efectoSocio(m))).toList();
    }

    static BigDecimal efectoSocio(Movimiento m) {
        if (m.getUsuarioId() == null || m.getAnulado()) {
            return null;
        }
        return switch (m.tipo()) {
            case CARGO, PAGO_SOCIO -> m.getImporte();
            case COBRO, ABONO -> m.getImporte().negate();
            case GASTO_SOCIO -> m.estado() == Estado.CONFIRMADO ? m.getImporte().negate() : null;
            default -> null;
        };
    }

    private Map<Integer, String> nombres(String jpql, Stream<Integer> ids) {
        Collection<Integer> conjunto = ids.filter(Objects::nonNull).collect(java.util.stream.Collectors.toSet());
        Map<Integer, String> nombres = new HashMap<>();
        if (!conjunto.isEmpty()) {
            em.createQuery(jpql, Object[].class).setParameter("ids", conjunto).getResultList()
                .forEach(f -> nombres.put((Integer) f[0], (String) f[1]));
        }
        return nombres;
    }

    @SuppressWarnings("unchecked")
    private Map<Integer, String> nombresSocios(Stream<Integer> ids) {
        Collection<Integer> conjunto = ids.filter(Objects::nonNull).collect(java.util.stream.Collectors.toSet());
        Map<Integer, String> nombres = new HashMap<>();
        if (!conjunto.isEmpty()) {
            ((List<Object[]>) em.createNativeQuery("SELECT id, " + NOMBRE_SOCIO + " FROM usuarios u WHERE id IN (:ids)")
                .setParameter("ids", conjunto).getResultList())
                .forEach(f -> nombres.put(((Number) f[0]).intValue(), (String) f[1]));
        }
        return nombres;
    }

    // ========== UTILIDADES ==========

    static <E extends Enum<E>> E enumValido(Class<E> tipo, String valor, String mensaje) {
        try {
            return Enum.valueOf(tipo, valor.trim().toUpperCase(Locale.ROOT));
        } catch (RuntimeException e) {
            throw TesoreriaException.invalido(mensaje);
        }
    }

    private static String vacioANull(String texto) {
        return texto == null || texto.isBlank() ? null : texto.trim();
    }

    static String recortar(String texto) {
        return texto.length() <= 255 ? texto : texto.substring(0, 254) + "…";
    }
}
