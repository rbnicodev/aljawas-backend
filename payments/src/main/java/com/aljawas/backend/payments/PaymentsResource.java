package com.aljawas.backend.payments;

import org.jboss.resteasy.reactive.ResponseStatus;
import com.aljawas.backend.auth.annotation.Secure;
import com.aljawas.backend.auth.filter.JwtSecurityContext.JwtPrincipal;
import com.aljawas.backend.payments.dto.CreateFacturaDto;
import com.aljawas.backend.payments.dto.CreatePagoDto;
import com.aljawas.backend.payments.dto.FacturaResponseDto;
import com.aljawas.backend.payments.dto.PagoResponseDto;
import com.aljawas.backend.payments.model.Factura;
import com.aljawas.backend.payments.model.Pago;
import com.aljawas.backend.payments.service.FacturaService;
import com.aljawas.backend.payments.service.PagoService;
import com.aljawas.backend.payments.service.PaymentsException;
import com.aljawas.backend.shared.ApiResponse;
import com.aljawas.backend.shared.paginacion.Pagina;
import com.aljawas.backend.shared.paginacion.PeticionPagina;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;
import java.util.List;

@Path("/api/payments")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class PaymentsResource {

    private static final String LISTAR = "payments.listar";
    private static final String PROCESAR = "payments.procesar";

    @Inject
    PagoService pagos;

    @Inject
    FacturaService facturas;

    @Context
    SecurityContext securityContext;

    @GET
    @Secure(permissions = {LISTAR})
    public ApiResponse<List<PagoResponseDto>> listarPagos(@QueryParam("localId") Integer localId,
                                @QueryParam("page") Integer page, @QueryParam("pageSize") Integer pageSize) {
        JwtPrincipal p = principal();
        Pagina<PagoResponseDto> data = pagos.paginaPorLocal(localDe(p, localId), PeticionPagina.de(page, pageSize))
            .map(PagoResponseDto::from);
        return paginada(data, "Cobros del local");
    }

    @GET
    @Path("/{id}")
    @Secure(permissions = {LISTAR})
    public ApiResponse<PagoResponseDto> obtenerPago(@PathParam("id") Integer id) {
        JwtPrincipal p = principal();
        Pago pago = pagos.obtenerPorId(id).orElseThrow(() -> noEncontrado("Cobro"));
        verificarLocal(p, pago.getLocalId());
        return ok(PagoResponseDto.from(pago), "Cobro");
    }

    @GET
    @Path("/usuario/{id}")
    @Secure(permissions = {LISTAR})
    public ApiResponse<List<PagoResponseDto>> pagosDeUsuario(@PathParam("id") Integer usuarioId,
                                   @QueryParam("page") Integer page, @QueryParam("pageSize") Integer pageSize) {
        JwtPrincipal p = principal();
        Integer local = Boolean.TRUE.equals(p.isGod()) ? null : p.getLocalId();
        Pagina<PagoResponseDto> data = pagos.paginaPorUsuario(usuarioId, local, PeticionPagina.de(page, pageSize))
            .map(PagoResponseDto::from);
        return paginada(data, "Cobros del usuario");
    }

    @POST
    @Secure(permissions = {PROCESAR})
    @ResponseStatus(201)
    public ApiResponse<PagoResponseDto> registrarPago(@Valid CreatePagoDto req) {
        JwtPrincipal p = principal();
        verificarLocal(p, req.localId());
        Pago pago = pagos.registrar(req.usuarioId(), req.localId(), req.monto(), req.facturaId(),
            req.descripcion(), req.metodoPago(), req.referencia());
        return created(PagoResponseDto.from(pago), "Cobro registrado");
    }

    @GET
    @Path("/facturas/local/{localId}")
    @Secure(permissions = {LISTAR})
    public ApiResponse<List<FacturaResponseDto>> facturasDeLocal(@PathParam("localId") Integer localId,
                                    @QueryParam("page") Integer page, @QueryParam("pageSize") Integer pageSize) {
        JwtPrincipal p = principal();
        verificarLocal(p, localId);
        return paginada(facturas.convertirADtos(facturas.paginaPorLocal(localId, PeticionPagina.de(page, pageSize))),
            "Facturas del local");
    }

    /** Facturas de un usuario y las comunes de su local. Solo el propio usuario, un god o quien tenga payments.listar. */
    @GET
    @Path("/facturas/usuario/{usuarioId}")
    @Secure
    public ApiResponse<List<FacturaResponseDto>> facturasDeUsuario(@PathParam("usuarioId") Integer usuarioId, @QueryParam("localId") Integer localId,
                                      @QueryParam("page") Integer page, @QueryParam("pageSize") Integer pageSize) {
        JwtPrincipal p = principal();
        if (!puedeVer(p, usuarioId)) {
            throw new PaymentsException(Response.Status.FORBIDDEN, "PERMISO_DENEGADO",
                "No tienes permiso para ver las facturas de este usuario");
        }
        return paginada(facturas.convertirADtos(
            facturas.paginaPorUsuario(localDe(p, localId), usuarioId, PeticionPagina.de(page, pageSize))),
            "Facturas del usuario");
    }

    @GET
    @Path("/facturas/{id}")
    @Secure(permissions = {LISTAR})
    public ApiResponse<FacturaResponseDto> obtenerFactura(@PathParam("id") Integer id) {
        JwtPrincipal p = principal();
        Factura factura = facturas.obtenerPorId(id).orElseThrow(() -> noEncontrado("Factura"));
        verificarLocal(p, factura.getLocalId());
        return ok(convertir(List.of(factura)).get(0), "Factura");
    }

    @POST
    @Path("/facturas")
    @Secure(permissions = {PROCESAR})
    @ResponseStatus(201)
    public ApiResponse<FacturaResponseDto> crearFactura(@Valid CreateFacturaDto req) {
        JwtPrincipal p = principal();
        verificarLocal(p, req.localId());
        Factura factura = facturas.crear(req.localId(), req.usuarioId(), req.concepto(), req.descripcion(), req.importe());
        return created(convertir(List.of(factura)).get(0), "Factura creada");
    }

    private List<FacturaResponseDto> convertir(List<Factura> lista) {
        return facturas.convertirADtos(lista);
    }

    private JwtPrincipal principal() {
        return (JwtPrincipal) securityContext.getUserPrincipal();
    }

    private boolean puedeVer(JwtPrincipal p, Integer usuarioId) {
        return Boolean.TRUE.equals(p.isGod())
            || usuarioId.equals(p.getUserId())
            || securityContext.isUserInRole(LISTAR);
    }

    /** Un usuario no god opera siempre sobre su local; el god debe indicar el localId. */
    private Integer localDe(JwtPrincipal p, Integer localIdSolicitado) {
        if (Boolean.TRUE.equals(p.isGod())) {
            if (localIdSolicitado == null) {
                throw new PaymentsException(Response.Status.BAD_REQUEST, "LOCAL_REQUERIDO",
                    "El usuario god debe indicar localId");
            }
            return localIdSolicitado;
        }
        if (localIdSolicitado != null) {
            verificarLocal(p, localIdSolicitado);
        }
        return p.getLocalId();
    }

    private void verificarLocal(JwtPrincipal p, Integer localIdRecurso) {
        if (!Boolean.TRUE.equals(p.isGod()) && !localIdRecurso.equals(p.getLocalId())) {
            throw noEncontrado("Recurso");
        }
    }

    private PaymentsException noEncontrado(String recurso) {
        return new PaymentsException(Response.Status.NOT_FOUND, "NO_ENCONTRADO", recurso + " no encontrado");
    }

    private <T> ApiResponse<T> ok(T data, String mensaje) {
        return ApiResponse.success(data, mensaje);
    }

    private <T> ApiResponse<List<T>> paginada(Pagina<T> pagina, String mensaje) {
        return ApiResponse.paginada(pagina, mensaje);
    }

    private <T> ApiResponse<T> created(T data, String mensaje) {
        return ApiResponse.success(data, mensaje);
    }
}
