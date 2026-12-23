package com.aljawas.backend.parametros;

import java.util.List;
import org.jboss.resteasy.reactive.ResponseStatus;
import com.aljawas.backend.shared.error.ApiException;
import com.aljawas.backend.auth.annotation.Secure;
import com.aljawas.backend.auth.filter.DetalleAuditoria;
import com.aljawas.backend.auth.filter.JwtSecurityContext;
import com.aljawas.backend.parametros.dto.ActualizarParametroDto;
import com.aljawas.backend.parametros.dto.CrearParametroDto;
import com.aljawas.backend.parametros.dto.ParametroDto;
import com.aljawas.backend.parametros.service.ParametroException;
import com.aljawas.backend.parametros.service.ParametrosService;
import com.aljawas.backend.shared.ApiResponse;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;

import static com.aljawas.backend.auth.annotation.Permisos.ADMIN_PARAMETROS;

/**
 * Parámetros de configuración por local. El admin del local gestiona los suyos;
 * el god puede indicar localId para gestionar los de cualquier local.
 */
@Path("/api/parametros")
public class ParametrosResource {

    @Inject
    ParametrosService parametrosService;

    @Inject
    DetalleAuditoria auditoria;

    @Context
    private SecurityContext securityContext;

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {ADMIN_PARAMETROS}, god = true)
    public ApiResponse<List<ParametroDto>> listar(@QueryParam("localId") Integer localId) {
        Integer ambito = localDeAmbito(localId);
        return ApiResponse.success(parametrosService.listar(ambito),
            "Parámetros obtenidos exitosamente");
    }

    @GET
    @Path("/{clave}")
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {ADMIN_PARAMETROS}, god = true)
    public ApiResponse<ParametroDto> obtener(@PathParam("clave") String clave, @QueryParam("localId") Integer localId) {
        Integer ambito = localDeAmbito(localId);
        return parametrosService.obtener(ambito, clave)
            .map(p -> ApiResponse.success(p, "Parámetro obtenido exitosamente"))
            .orElseThrow(() -> noEncontrado(clave));
    }

    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {ADMIN_PARAMETROS}, god = true)
    @ResponseStatus(201)
    public ApiResponse<ParametroDto> crear(CrearParametroDto dto, @QueryParam("localId") Integer localId) {
        if (dto == null) {
            throw new ApiException(Response.Status.BAD_REQUEST, "BODY_REQUERIDO", "Debe enviar los datos del parámetro");
        }
        ParametroDto creado = parametrosService.crear(localDeAmbito(localId), dto);
        return ApiResponse.success(creado, "Parámetro creado exitosamente");
    }

    @PUT
    @Path("/{clave}")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {ADMIN_PARAMETROS}, god = true)
    public ApiResponse<ParametroDto> actualizar(@PathParam("clave") String clave, ActualizarParametroDto dto,
                               @QueryParam("localId") Integer localId) {
        if (dto == null) {
            throw new ApiException(Response.Status.BAD_REQUEST, "BODY_REQUERIDO", "Debe enviar los datos a modificar");
        }
        Integer ambito = localDeAmbito(localId);
        String antes = parametrosService.texto(ambito, clave).orElse(null);
        return parametrosService.actualizar(ambito, clave, dto)
            .map(p -> {
                auditoria.cambio(antes, p.valor());
                return p;
            })
            .map(p -> ApiResponse.success(p, "Parámetro actualizado exitosamente"))
            .orElseThrow(() -> noEncontrado(clave));
    }

    @DELETE
    @Path("/{clave}")
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {ADMIN_PARAMETROS}, god = true)
    public ApiResponse<Void> eliminar(@PathParam("clave") String clave, @QueryParam("localId") Integer localId) {
        if (!parametrosService.eliminar(localDeAmbito(localId), clave)) {
            throw noEncontrado(clave);
        }
        return ApiResponse.success(null, "Parámetro eliminado exitosamente");
    }

    /** El admin trabaja siempre sobre su local; el god debe indicar localId. */
    private Integer localDeAmbito(Integer localIdSolicitado) {
        JwtSecurityContext.JwtPrincipal solicitante =
            (JwtSecurityContext.JwtPrincipal) securityContext.getUserPrincipal();
        if (Boolean.TRUE.equals(solicitante.isGod())) {
            if (localIdSolicitado == null) {
                throw new ParametroException(Response.Status.BAD_REQUEST, "LOCAL_REQUERIDO",
                    "El usuario god debe indicar localId");
            }
            return localIdSolicitado;
        }
        if (localIdSolicitado != null && !localIdSolicitado.equals(solicitante.getLocalId())) {
            throw new ParametroException(Response.Status.FORBIDDEN, "LOCAL_NO_PERMITIDO",
                "Solo puedes gestionar parámetros de tu local");
        }
        return solicitante.getLocalId();
    }

    private ApiException noEncontrado(String clave) {
        return new ApiException(Response.Status.NOT_FOUND, "NO_ENCONTRADO", "Parámetro no encontrado: " + clave);
    }
}
