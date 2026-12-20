package com.aljawas.backend.inventario;

import static com.aljawas.backend.auth.annotation.Permisos.INVENTARIO_GESTIONAR;
import static com.aljawas.backend.auth.annotation.Permisos.INVENTARIO_USAR;

import com.aljawas.backend.auth.annotation.Secure;
import com.aljawas.backend.auth.filter.JwtSecurityContext.JwtPrincipal;
import com.aljawas.backend.inventario.dto.CantidadRequest;
import com.aljawas.backend.inventario.dto.CompraRequest;
import com.aljawas.backend.inventario.dto.MovimientoInventarioResponse;
import com.aljawas.backend.inventario.dto.PendienteResponse;
import com.aljawas.backend.inventario.dto.ProductoRequest;
import com.aljawas.backend.inventario.dto.ProductoResponse;
import com.aljawas.backend.inventario.dto.RecuentoRequest;
import com.aljawas.backend.inventario.service.InventarioService;
import com.aljawas.backend.shared.ApiResponse;
import com.aljawas.backend.shared.error.ApiException;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.DefaultValue;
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
import java.util.List;
import org.jboss.resteasy.reactive.ResponseStatus;

/**
 * Inventario de existencias. Cualquier socio con {@code inventario.usar} ve los productos y apunta lo que gasta o
 * repone; el catálogo, las compras, los recuentos y lo de otros socios exigen {@code inventario.gestionar}.
 */
@Path("/api/inventario")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class InventarioResource {

    @Inject
    InventarioService inventario;

    @Context
    SecurityContext securityContext;

    // ========== PRODUCTOS ==========

    /** Productos activos (con {@code inactivos=true}, también los desactivados; solo quien gestiona). */
    @GET
    @Path("/productos")
    @Secure(permissions = {INVENTARIO_USAR, INVENTARIO_GESTIONAR})
    public ApiResponse<List<ProductoResponse>> productos(@QueryParam("inactivos") @DefaultValue("false") boolean inactivos,
                                                         @QueryParam("localId") Integer localId) {
        JwtPrincipal p = principal();
        return ApiResponse.success(inventario.listar(local(localId), p.getUserId(), inactivos && gestiona(p)), "Productos");
    }

    @POST
    @Path("/productos")
    @ResponseStatus(201)
    @Secure(permissions = {INVENTARIO_GESTIONAR})
    public ApiResponse<ProductoResponse> crear(@Valid ProductoRequest req, @QueryParam("localId") Integer localId) {
        return ApiResponse.success(inventario.crear(local(localId), principal().getUserId(), req), "Producto creado");
    }

    @PUT
    @Path("/productos/{id}")
    @Secure(permissions = {INVENTARIO_GESTIONAR})
    public ApiResponse<ProductoResponse> actualizar(@PathParam("id") Integer id, @Valid ProductoRequest req,
                                                    @QueryParam("localId") Integer localId) {
        return ApiResponse.success(inventario.actualizar(local(localId), id, req), "Producto actualizado");
    }

    @DELETE
    @Path("/productos/{id}")
    @ResponseStatus(204)
    @Secure(permissions = {INVENTARIO_GESTIONAR})
    public void borrar(@PathParam("id") Integer id, @QueryParam("localId") Integer localId) {
        inventario.borrar(local(localId), id);
    }

    // ========== GASTAR Y REPONER ==========

    @POST
    @Path("/productos/{id}/consumir")
    @Secure(permissions = {INVENTARIO_USAR, INVENTARIO_GESTIONAR})
    public ApiResponse<MovimientoInventarioResponse> consumir(@PathParam("id") Integer id, @Valid CantidadRequest req,
                                                              @QueryParam("localId") Integer localId) {
        JwtPrincipal p = principal();
        return ApiResponse.success(inventario.consumir(local(localId), p.getUserId(), socio(p, req), id, req), "Apuntado");
    }

    @POST
    @Path("/productos/{id}/reponer")
    @Secure(permissions = {INVENTARIO_USAR, INVENTARIO_GESTIONAR})
    public ApiResponse<MovimientoInventarioResponse> reponer(@PathParam("id") Integer id, @Valid CantidadRequest req,
                                                             @QueryParam("localId") Integer localId) {
        JwtPrincipal p = principal();
        return ApiResponse.success(inventario.reponer(local(localId), p.getUserId(), socio(p, req), id, req), "Apuntado");
    }

    // ========== COMPRAS Y RECUENTOS ==========

    @POST
    @Path("/productos/{id}/compra")
    @Secure(permissions = {INVENTARIO_GESTIONAR})
    public ApiResponse<MovimientoInventarioResponse> comprar(@PathParam("id") Integer id, @Valid CompraRequest req,
                                                             @QueryParam("localId") Integer localId) {
        return ApiResponse.success(inventario.comprar(local(localId), principal().getUserId(), id, req), "Compra apuntada");
    }

    @POST
    @Path("/productos/{id}/recuento")
    @Secure(permissions = {INVENTARIO_GESTIONAR})
    public ApiResponse<MovimientoInventarioResponse> recontar(@PathParam("id") Integer id, @Valid RecuentoRequest req,
                                                              @QueryParam("localId") Integer localId) {
        return ApiResponse.success(inventario.recontar(local(localId), principal().getUserId(), id, req), "Recuento apuntado");
    }

    // ========== HISTORIAL ==========

    /** Quien gestiona ve todo (y puede filtrar por socio); el resto, solo lo suyo. */
    @GET
    @Path("/movimientos")
    @Secure(permissions = {INVENTARIO_USAR, INVENTARIO_GESTIONAR})
    public ApiResponse<List<MovimientoInventarioResponse>> movimientos(@QueryParam("productoId") Integer productoId,
                                                                       @QueryParam("usuarioId") Integer usuarioId,
                                                                       @QueryParam("page") @DefaultValue("0") int page,
                                                                       @QueryParam("pageSize") @DefaultValue("30") int pageSize,
                                                                       @QueryParam("localId") Integer localId) {
        JwtPrincipal p = principal();
        return ApiResponse.success(inventario.historial(local(localId), p.getUserId(), gestiona(p), productoId, usuarioId,
            page, Math.min(Math.max(pageSize, 1), 100)), "Movimientos");
    }

    @POST
    @Path("/movimientos/{id}/anular")
    @Secure(permissions = {INVENTARIO_USAR, INVENTARIO_GESTIONAR})
    public ApiResponse<MovimientoInventarioResponse> anular(@PathParam("id") Integer id,
                                                            @QueryParam("localId") Integer localId) {
        JwtPrincipal p = principal();
        return ApiResponse.success(inventario.anular(local(localId), p.getUserId(), gestiona(p), id), "Deshecho");
    }

    /** Lo que hay sin reponer: lo propio, o de todos los socios con {@code todos=true} (solo quien gestiona). */
    @GET
    @Path("/pendientes")
    @Secure(permissions = {INVENTARIO_USAR, INVENTARIO_GESTIONAR})
    public ApiResponse<List<PendienteResponse>> pendientes(@QueryParam("todos") @DefaultValue("false") boolean todos,
                                                           @QueryParam("localId") Integer localId) {
        JwtPrincipal p = principal();
        return ApiResponse.success(inventario.pendientes(local(localId), todos && gestiona(p) ? null : p.getUserId()),
            "Pendiente de reponer");
    }

    // ========== AUXILIARES ==========

    /** A quién se apunta: a uno mismo, o al socio indicado si se gestiona el inventario. */
    private static Integer socio(JwtPrincipal p, CantidadRequest req) {
        if (req.usuarioId() == null || req.usuarioId().equals(p.getUserId())) {
            return p.getUserId();
        }
        if (!gestiona(p)) {
            throw new ApiException(Response.Status.FORBIDDEN, "SIN_PERMISO", "Solo puedes apuntar lo tuyo");
        }
        return req.usuarioId();
    }

    private static boolean gestiona(JwtPrincipal p) {
        return p.tienePermiso(INVENTARIO_GESTIONAR);
    }

    private JwtPrincipal principal() {
        return (JwtPrincipal) securityContext.getUserPrincipal();
    }

    /** Local sobre el que opera: el del token; el god debe indicarlo. */
    private Integer local(Integer localId) {
        JwtPrincipal p = principal();
        if (Boolean.TRUE.equals(p.isGod())) {
            if (localId == null) {
                throw new ApiException(Response.Status.BAD_REQUEST, "LOCAL_REQUERIDO", "Indica localId");
            }
            return localId;
        }
        if (p.getLocalId() == null) {
            throw new ApiException(Response.Status.FORBIDDEN, "SIN_LOCAL", "El usuario no tiene local asignado");
        }
        return p.getLocalId();
    }
}
