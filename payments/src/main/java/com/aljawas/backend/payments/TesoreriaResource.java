package com.aljawas.backend.payments;

import static com.aljawas.backend.auth.annotation.Permisos.PAYMENTS_LISTAR;
import static com.aljawas.backend.auth.annotation.Permisos.PAYMENTS_PROCESAR;

import com.aljawas.backend.auth.annotation.Secure;
import com.aljawas.backend.auth.filter.JwtSecurityContext.JwtPrincipal;
import com.aljawas.backend.mail.ResultadoEnvio;
import com.aljawas.backend.payments.dto.AdjuntarRequest;
import com.aljawas.backend.payments.dto.AvisoDeudasRequest;
import com.aljawas.backend.payments.dto.AprobarGastoRequest;
import com.aljawas.backend.payments.dto.CargoMasivoRequest;
import com.aljawas.backend.payments.dto.CargoMasivoResponse;
import com.aljawas.backend.payments.dto.CategoriaRequest;
import com.aljawas.backend.payments.dto.CategoriaResponse;
import com.aljawas.backend.payments.dto.CuentaRequest;
import com.aljawas.backend.payments.dto.CuentaResponse;
import com.aljawas.backend.payments.dto.CuotaRequest;
import com.aljawas.backend.payments.dto.CuotaResponse;
import com.aljawas.backend.payments.dto.DiaCuotaRequest;
import com.aljawas.backend.payments.dto.ExencionRequest;
import com.aljawas.backend.payments.dto.GastoFijoRequest;
import com.aljawas.backend.payments.dto.GastoFijoResponse;
import com.aljawas.backend.payments.dto.GastoSocioRequest;
import com.aljawas.backend.payments.dto.MiCuentaResponse;
import com.aljawas.backend.payments.dto.MotivoRequest;
import com.aljawas.backend.payments.dto.MovimientoRequest;
import com.aljawas.backend.payments.dto.MovimientoResponse;
import com.aljawas.backend.payments.dto.PagarPendienteRequest;
import com.aljawas.backend.payments.dto.PagoPendienteResponse;
import com.aljawas.backend.payments.dto.ResumenResponse;
import com.aljawas.backend.payments.dto.SocioSaldoResponse;
import com.aljawas.backend.payments.service.AvisosDeuda;
import com.aljawas.backend.payments.service.CuotasService;
import com.aljawas.backend.payments.service.ExportadorExcel;
import com.aljawas.backend.payments.service.ExportadorPdf;
import com.aljawas.backend.payments.service.InformeContable;
import com.aljawas.backend.payments.service.InformeContableService;
import com.aljawas.backend.payments.service.FiltroMovimientos;
import com.aljawas.backend.payments.service.GastosFijosService;
import com.aljawas.backend.payments.service.NotificacionesPago;
import com.aljawas.backend.payments.service.TesoreriaException;
import com.aljawas.backend.payments.service.TesoreriaService;
import com.aljawas.backend.payments.model.Movimiento;
import com.aljawas.backend.shared.ApiResponse;
import com.aljawas.backend.shared.paginacion.PeticionPagina;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import org.jboss.resteasy.reactive.ResponseStatus;

/**
 * Tesorería del local. Cada socio ve su cuenta y comunica los gastos que adelanta; el libro, las cuentas de
 * dinero y el resumen son solo para quien tiene {@code payments.listar} (tesorero y junta), y apuntar o revisar
 * exige {@code payments.procesar}.
 */
@Path("/api/tesoreria")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class TesoreriaResource {

    @Inject
    TesoreriaService tesoreria;

    @Inject
    CuotasService cuotas;

    @Inject
    AvisosDeuda avisos;

    @Inject
    GastosFijosService gastosFijos;

    @Inject
    NotificacionesPago notificaciones;

    @Inject
    InformeContableService informes;

    @Context
    SecurityContext securityContext;

    // ========== MI CUENTA (cualquier socio) ==========

    @GET
    @Path("/mi-cuenta")
    @Secure
    public ApiResponse<MiCuentaResponse> miCuenta() {
        JwtPrincipal p = principal();
        Integer local = localPropio(p);
        return ApiResponse.success(new MiCuentaResponse(tesoreria.saldoSocio(local, p.getUserId()), cuotas.cuota(local),
            tesoreria.exentoCuota(p.getUserId()), tesoreria.gastosPendientes(local, p.getUserId())), "Tu cuenta");
    }

    @GET
    @Path("/mi-cuenta/movimientos")
    @Secure
    public ApiResponse<List<MovimientoResponse>> misMovimientos(@QueryParam("page") Integer page,
                                                                 @QueryParam("pageSize") Integer pageSize) {
        JwtPrincipal p = principal();
        return ApiResponse.paginada(tesoreria.movimientos(localPropio(p), FiltroMovimientos.deSocio(p.getUserId()),
            PeticionPagina.de(page, pageSize)), "Tus movimientos");
    }

    /** Comunicar un gasto pagado de su bolsillo; queda pendiente de que lo apruebe el tesorero. */
    @POST
    @Path("/mi-cuenta/gastos")
    @ResponseStatus(201)
    @Secure
    public ApiResponse<MovimientoResponse> comunicarGasto(@Valid GastoSocioRequest req) {
        JwtPrincipal p = principal();
        MovimientoResponse gasto = tesoreria.registrarGastoSocio(localPropio(p), p.getUserId(), req);
        notificaciones.gastoPorRevisar(localPropio(p), p.getUserId(), gasto);
        return ApiResponse.success(gasto, "Gasto enviado al tesorero");
    }

    @DELETE
    @Path("/mi-cuenta/gastos/{id}")
    @Secure
    public void retirarGasto(@PathParam("id") Integer id) {
        JwtPrincipal p = principal();
        tesoreria.retirarGasto(localPropio(p), id, p.getUserId());
    }

    @GET
    @Path("/categorias")
    @Secure
    public ApiResponse<List<CategoriaResponse>> categorias(@QueryParam("localId") Integer localId) {
        return ApiResponse.success(tesoreria.categorias(local(localId)), "Categorías");
    }

    // ========== RESUMEN Y CUENTAS DE DINERO ==========

    @GET
    @Path("/resumen")
    @Secure(permissions = {PAYMENTS_LISTAR})
    public ApiResponse<ResumenResponse> resumen(@QueryParam("anio") Integer anio, @QueryParam("localId") Integer localId) {
        Integer local = local(localId);
        int ejercicio = anio == null ? LocalDate.now().getYear() : anio;
        return ApiResponse.success(tesoreria.resumen(local, ejercicio, cuotas.cuota(local)), "Resumen de tesorería");
    }

    @GET
    @Path("/cuentas")
    @Secure(permissions = {PAYMENTS_LISTAR})
    public ApiResponse<List<CuentaResponse>> cuentas(@QueryParam("localId") Integer localId) {
        return ApiResponse.success(tesoreria.cuentas(local(localId)), "Cuentas");
    }

    @POST
    @Path("/cuentas")
    @ResponseStatus(201)
    @Secure(permissions = {PAYMENTS_PROCESAR})
    public ApiResponse<CuentaResponse> crearCuenta(@Valid CuentaRequest req, @QueryParam("localId") Integer localId) {
        return ApiResponse.success(tesoreria.crearCuenta(local(localId), req), "Cuenta creada");
    }

    @PUT
    @Path("/cuentas/{id}")
    @Secure(permissions = {PAYMENTS_PROCESAR})
    public ApiResponse<CuentaResponse> actualizarCuenta(@PathParam("id") Integer id, @Valid CuentaRequest req,
                                                        @QueryParam("localId") Integer localId) {
        return ApiResponse.success(tesoreria.actualizarCuenta(local(localId), id, req), "Cuenta actualizada");
    }

    @POST
    @Path("/categorias")
    @ResponseStatus(201)
    @Secure(permissions = {PAYMENTS_PROCESAR})
    public ApiResponse<CategoriaResponse> crearCategoria(@Valid CategoriaRequest req, @QueryParam("localId") Integer localId) {
        return ApiResponse.success(tesoreria.crearCategoria(local(localId), req), "Categoría creada");
    }

    @PUT
    @Path("/categorias/{id}")
    @Secure(permissions = {PAYMENTS_PROCESAR})
    public ApiResponse<CategoriaResponse> actualizarCategoria(@PathParam("id") Integer id, @Valid CategoriaRequest req,
                                                              @QueryParam("localId") Integer localId) {
        return ApiResponse.success(tesoreria.actualizarCategoria(local(localId), id, req), "Categoría actualizada");
    }

    // ========== EXPORTAR PARA LA GESTORÍA ==========

    private static final String XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    /**
     * Contabilidad de un periodo en Excel ({@code formato=xlsx}) o PDF ({@code formato=pdf}). Sin fechas, el año
     * en curso.
     */
    @GET
    @Path("/exportar")
    @Produces({XLSX, "application/pdf"})
    @Secure(permissions = {PAYMENTS_LISTAR})
    public Response exportar(@QueryParam("formato") String formato, @QueryParam("desde") LocalDate desde,
                             @QueryParam("hasta") LocalDate hasta, @QueryParam("localId") Integer localId) {
        String extension = formato == null ? "" : formato.trim().toLowerCase(java.util.Locale.ROOT);
        if (!extension.equals("xlsx") && !extension.equals("pdf")) {
            throw new TesoreriaException(Response.Status.BAD_REQUEST, "FORMATO_INVALIDO", "El formato debe ser xlsx o pdf");
        }
        LocalDate hoy = LocalDate.now();
        LocalDate inicio = desde != null ? desde : LocalDate.of(hoy.getYear(), 1, 1);
        LocalDate fin = hasta != null ? hasta : LocalDate.of(inicio.getYear(), 12, 31);
        InformeContable informe = informes.generar(local(localId), inicio, fin, principal().getUserId());
        boolean excel = extension.equals("xlsx");
        byte[] contenido = excel ? ExportadorExcel.generar(informe) : ExportadorPdf.generar(informe);
        String nombre = "contabilidad-" + inicio + "-a-" + fin + "." + extension;
        return Response.ok(contenido, excel ? XLSX : "application/pdf")
            .header("Content-Disposition", "attachment; filename=\"" + nombre + "\"")
            .header("Cache-Control", "no-store")
            .build();
    }

    // ========== LIBRO DE MOVIMIENTOS ==========

    @GET
    @Path("/movimientos")
    @Secure(permissions = {PAYMENTS_LISTAR})
    public ApiResponse<List<MovimientoResponse>> movimientos(
            @QueryParam("desde") LocalDate desde, @QueryParam("hasta") LocalDate hasta,
            @QueryParam("tipo") String tipo, @QueryParam("estado") String estado,
            @QueryParam("cuentaId") Integer cuentaId, @QueryParam("categoriaId") Integer categoriaId,
            @QueryParam("usuarioId") Integer usuarioId, @QueryParam("anulados") Boolean anulados,
            @QueryParam("page") Integer page, @QueryParam("pageSize") Integer pageSize,
            @QueryParam("localId") Integer localId) {
        FiltroMovimientos filtro = new FiltroMovimientos(desde, hasta, tipo, cuentaId, categoriaId, usuarioId, estado,
            Boolean.TRUE.equals(anulados));
        return ApiResponse.paginada(tesoreria.movimientos(local(localId), filtro, PeticionPagina.de(page, pageSize)),
            "Movimientos");
    }

    /** Un movimiento: el tesorero ve cualquiera; un socio, solo los suyos. */
    @GET
    @Path("/movimientos/{id}")
    @Secure
    public ApiResponse<MovimientoResponse> movimiento(@PathParam("id") Integer id, @QueryParam("localId") Integer localId) {
        JwtPrincipal p = principal();
        Movimiento m = tesoreria.movimiento(local(localId), id);
        if (!p.tienePermiso(PAYMENTS_LISTAR) && !p.getUserId().equals(m.getUsuarioId())) {
            throw TesoreriaException.noEncontrado("Movimiento");
        }
        return ApiResponse.success(tesoreria.aDto(m), "Movimiento");
    }

    @POST
    @Path("/movimientos")
    @ResponseStatus(201)
    @Secure(permissions = {PAYMENTS_PROCESAR})
    public ApiResponse<MovimientoResponse> registrar(@Valid MovimientoRequest req, @QueryParam("localId") Integer localId) {
        return ApiResponse.success(tesoreria.registrar(local(localId), principal().getUserId(), req), "Movimiento apuntado");
    }

    /** Pago puntual cargado a varios socios (o a todos). */
    @POST
    @Path("/cargos")
    @ResponseStatus(201)
    @Secure(permissions = {PAYMENTS_PROCESAR})
    public ApiResponse<CargoMasivoResponse> cargarASocios(@Valid CargoMasivoRequest req, @QueryParam("localId") Integer localId) {
        return ApiResponse.success(tesoreria.cargarASocios(local(localId), principal().getUserId(), req), "Cargos creados");
    }

    /** Abono a varios socios (o a todos): lo contrario del cargo masivo, p. ej. el sobrante de una derrama. */
    @POST
    @Path("/abonos")
    @ResponseStatus(201)
    @Secure(permissions = {PAYMENTS_PROCESAR})
    public ApiResponse<CargoMasivoResponse> abonarASocios(@Valid CargoMasivoRequest req, @QueryParam("localId") Integer localId) {
        return ApiResponse.success(tesoreria.abonarASocios(local(localId), principal().getUserId(), req), "Abonos creados");
    }

    @POST
    @Path("/movimientos/{id}/anular")
    @Secure(permissions = {PAYMENTS_PROCESAR})
    public ApiResponse<MovimientoResponse> anular(@PathParam("id") Integer id, @Valid MotivoRequest req,
                                                  @QueryParam("localId") Integer localId) {
        return ApiResponse.success(tesoreria.anular(local(localId), id, principal().getUserId(), req.motivo()),
            "Movimiento anulado");
    }

    /** Añade o quita (adjuntoId null) la foto del justificante. */
    @PUT
    @Path("/movimientos/{id}/adjunto")
    @Secure(permissions = {PAYMENTS_PROCESAR})
    public ApiResponse<MovimientoResponse> adjuntar(@PathParam("id") Integer id, AdjuntarRequest req,
                                                    @QueryParam("localId") Integer localId) {
        return ApiResponse.success(tesoreria.adjuntar(local(localId), id, req == null ? null : req.adjuntoId()),
            "Justificante actualizado");
    }

    @POST
    @Path("/movimientos/{id}/aprobar")
    @Secure(permissions = {PAYMENTS_PROCESAR})
    public ApiResponse<MovimientoResponse> aprobarGasto(@PathParam("id") Integer id, @Valid AprobarGastoRequest req,
                                                        @QueryParam("localId") Integer localId) {
        MovimientoResponse gasto = tesoreria.aprobar(local(localId), id, principal().getUserId(), req);
        notificaciones.gastoRevisado(gasto, principal().getUserId(), req.cuentaId() != null);
        return ApiResponse.success(gasto, "Gasto aprobado");
    }

    @POST
    @Path("/movimientos/{id}/rechazar")
    @Secure(permissions = {PAYMENTS_PROCESAR})
    public ApiResponse<MovimientoResponse> rechazarGasto(@PathParam("id") Integer id, @Valid MotivoRequest req,
                                                         @QueryParam("localId") Integer localId) {
        MovimientoResponse gasto = tesoreria.rechazar(local(localId), id, principal().getUserId(), req.motivo());
        notificaciones.gastoRevisado(gasto, principal().getUserId(), false);
        return ApiResponse.success(gasto, "Gasto rechazado");
    }

    // ========== SOCIOS Y CUOTAS ==========

    @GET
    @Path("/socios")
    @Secure(permissions = {PAYMENTS_LISTAR})
    public ApiResponse<List<SocioSaldoResponse>> socios(@QueryParam("localId") Integer localId) {
        return ApiResponse.success(tesoreria.socios(local(localId), null), "Saldos de socios");
    }

    @GET
    @Path("/socios/{id}")
    @Secure(permissions = {PAYMENTS_LISTAR})
    public ApiResponse<SocioSaldoResponse> socio(@PathParam("id") Integer id, @QueryParam("localId") Integer localId) {
        return ApiResponse.success(tesoreria.socio(local(localId), id), "Saldo del socio");
    }

    @PUT
    @Path("/socios/{id}/exencion")
    @Secure(permissions = {PAYMENTS_PROCESAR})
    public ApiResponse<SocioSaldoResponse> fijarExencion(@PathParam("id") Integer id, @Valid ExencionRequest req,
                                                         @QueryParam("localId") Integer localId) {
        Integer local = local(localId);
        tesoreria.fijarExencion(local, id, req.exento());
        return ApiResponse.success(tesoreria.socio(local, id), req.exento() ? "Socio exento de cuota" : "Socio con cuota");
    }

    @GET
    @Path("/cuota")
    @Secure(permissions = {PAYMENTS_PROCESAR})
    public ApiResponse<CuotaResponse> cuota(@QueryParam("localId") Integer localId) {
        return ApiResponse.success(cuotas.estado(local(localId)), "Cuota mensual");
    }

    /** Cambia la cuota desde un mes. El servidor carga cada día la del mes en curso a quien no la tenga. */
    @PUT
    @Path("/cuota")
    @Secure(permissions = {PAYMENTS_PROCESAR})
    public ApiResponse<CuotaResponse> fijarCuota(@Valid CuotaRequest req, @QueryParam("localId") Integer localId) {
        return ApiResponse.success(cuotas.fijarCuota(local(localId), req.importe(), req.desde(), principal().getUserId()),
            "Cuota mensual actualizada");
    }

    /** Cambia el día del mes anterior en que se carga la cuota (0 = el día 1 de su mes). */
    @PUT
    @Path("/cuota/dia-carga")
    @Secure(permissions = {PAYMENTS_PROCESAR})
    public ApiResponse<CuotaResponse> fijarDiaCuota(@Valid DiaCuotaRequest req, @QueryParam("localId") Integer localId) {
        return ApiResponse.success(cuotas.fijarDiaCarga(local(localId), req.dia()), "Día de carga de la cuota actualizado");
    }

    // ========== GASTOS FIJOS ==========

    /** Gastos que se repiten cada mes, pagados por un socio o por el local desde una cuenta. */
    @GET
    @Path("/gastos-fijos")
    @Secure(permissions = {PAYMENTS_LISTAR})
    public ApiResponse<List<GastoFijoResponse>> gastosFijos(@QueryParam("localId") Integer localId) {
        return ApiResponse.success(gastosFijos.listar(local(localId)), "Gastos fijos");
    }

    @POST
    @Path("/gastos-fijos")
    @ResponseStatus(201)
    @Secure(permissions = {PAYMENTS_PROCESAR})
    public ApiResponse<GastoFijoResponse> crearGastoFijo(@Valid GastoFijoRequest req, @QueryParam("localId") Integer localId) {
        return ApiResponse.success(gastosFijos.crear(local(localId), req, LocalDate.now()), "Gasto fijo creado");
    }

    @PUT
    @Path("/gastos-fijos/{id}")
    @Secure(permissions = {PAYMENTS_PROCESAR})
    public ApiResponse<GastoFijoResponse> actualizarGastoFijo(@PathParam("id") Integer id, @Valid GastoFijoRequest req,
                                                              @QueryParam("localId") Integer localId) {
        return ApiResponse.success(gastosFijos.actualizar(local(localId), id, req, LocalDate.now()), "Gasto fijo actualizado");
    }

    /** Deja de apuntarse; lo ya apuntado en meses anteriores se queda. */
    @DELETE
    @Path("/gastos-fijos/{id}")
    @Secure(permissions = {PAYMENTS_PROCESAR})
    public void borrarGastoFijo(@PathParam("id") Integer id, @QueryParam("localId") Integer localId) {
        gastosFijos.borrar(local(localId), id);
    }

    /** Lo que el local debe pagar (gastos fijos no domiciliados) y aún no ha salido de ninguna cuenta. */
    @GET
    @Path("/pagos-pendientes")
    @Secure(permissions = {PAYMENTS_LISTAR})
    public ApiResponse<List<PagoPendienteResponse>> pagosPendientes(@QueryParam("localId") Integer localId) {
        return ApiResponse.success(gastosFijos.pendientes(local(localId)), "Pagos pendientes");
    }

    /** Se ha pagado: se apunta el gasto con la cuenta, fecha e importe reales. */
    @POST
    @Path("/pagos-pendientes/{id}/pagar")
    @Secure(permissions = {PAYMENTS_PROCESAR})
    public ApiResponse<MovimientoResponse> pagarPendiente(@PathParam("id") Integer id, @Valid PagarPendienteRequest req,
                                                          @QueryParam("localId") Integer localId) {
        return ApiResponse.success(gastosFijos.pagar(local(localId), id, principal().getUserId(), req), "Pago apuntado");
    }

    /** No hay que pagarlo: deja de estar pendiente sin apuntar ningún gasto. */
    @POST
    @Path("/pagos-pendientes/{id}/descartar")
    @Secure(permissions = {PAYMENTS_PROCESAR})
    public void descartarPendiente(@PathParam("id") Integer id, @Valid MotivoRequest req, @QueryParam("localId") Integer localId) {
        gastosFijos.descartar(local(localId), id, principal().getUserId(), req.motivo());
    }

    // ========== AVISO DE DEUDAS ==========

    /** Día del mes del aviso automático a deudores y cuándo salió el último. */
    @GET
    @Path("/aviso-deudas")
    @Secure(permissions = {PAYMENTS_PROCESAR})
    public ApiResponse<AvisosDeuda.Configuracion> avisoDeudas(@QueryParam("localId") Integer localId) {
        return ApiResponse.success(avisos.configuracion(local(localId)), "Aviso de deudas");
    }

    @PUT
    @Path("/aviso-deudas")
    @Secure(permissions = {PAYMENTS_PROCESAR})
    public ApiResponse<AvisosDeuda.Configuracion> fijarAvisoDeudas(@Valid AvisoDeudasRequest req,
                                                                 @QueryParam("localId") Integer localId) {
        return ApiResponse.success(avisos.fijarDia(local(localId), req.dia()), "Aviso de deudas actualizado");
    }

    /** Envía ya el email a cada socio que debe dinero (lo mismo que hace el servidor el día configurado). */
    @POST
    @Path("/aviso-deudas/enviar")
    @Secure(permissions = {PAYMENTS_PROCESAR})
    public ApiResponse<ResultadoEnvio> enviarAvisoDeudas(@QueryParam("localId") Integer localId) {
        ResultadoEnvio r = avisos.enviarAMano(local(localId), java.time.LocalDate.now());
        if (r.enviados() == 0 && r.fallidos() > 0) {
            throw new TesoreriaException(Response.Status.SERVICE_UNAVAILABLE, "EMAIL_NO_ENVIADO",
                "No se ha podido enviar ningún email. Inténtalo más tarde.");
        }
        return ApiResponse.success(r, r.enviados() == 0 ? "Nadie debe dinero" : "Avisos enviados");
    }

    // ========== AUXILIARES ==========

    private JwtPrincipal principal() {
        return (JwtPrincipal) securityContext.getUserPrincipal();
    }

    /** Local sobre el que opera: el del token (localId se conserva por compatibilidad del contrato). */
    private Integer local(Integer localId) {
        JwtPrincipal p = principal();
        return localPropio(p);
    }

    /** La cuenta personal solo tiene sentido para un socio con local. */
    private static Integer localPropio(JwtPrincipal p) {
        if (p.getLocalId() == null) {
            throw new TesoreriaException(Response.Status.FORBIDDEN, "SIN_LOCAL", "El usuario no tiene local asignado");
        }
        return p.getLocalId();
    }
}
