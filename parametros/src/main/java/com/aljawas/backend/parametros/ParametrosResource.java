package com.aljawas.backend.parametros;

import com.aljawas.backend.auth.annotation.Secure;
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

    @Context
    private SecurityContext securityContext;

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {ADMIN_PARAMETROS})
    public Response listar(@QueryParam("localId") Integer localId) {
        try {
            Integer ambito = localDeAmbito(localId);
            return Response.ok(ApiResponse.success(parametrosService.listar(ambito),
                "Parámetros obtenidos exitosamente")).build();
        } catch (ParametroException e) {
            return error(e);
        }
    }

    @GET
    @Path("/{clave}")
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {ADMIN_PARAMETROS})
    public Response obtener(@PathParam("clave") String clave, @QueryParam("localId") Integer localId) {
        try {
            Integer ambito = localDeAmbito(localId);
            return parametrosService.obtener(ambito, clave)
                .map(p -> Response.ok(ApiResponse.success(p, "Parámetro obtenido exitosamente")).build())
                .orElseGet(() -> noEncontrado(clave));
        } catch (ParametroException e) {
            return error(e);
        }
    }

    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {ADMIN_PARAMETROS})
    public Response crear(CrearParametroDto dto, @QueryParam("localId") Integer localId) {
        try {
            if (dto == null) {
                return Response.status(Response.Status.BAD_REQUEST)
                    .entity(ApiResponse.error("BODY_REQUERIDO", "Debe enviar los datos del parámetro"))
                    .build();
            }
            ParametroDto creado = parametrosService.crear(localDeAmbito(localId), dto);
            return Response.status(Response.Status.CREATED)
                .entity(ApiResponse.success(creado, "Parámetro creado exitosamente"))
                .build();
        } catch (ParametroException e) {
            return error(e);
        }
    }

    @PUT
    @Path("/{clave}")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {ADMIN_PARAMETROS})
    public Response actualizar(@PathParam("clave") String clave, ActualizarParametroDto dto,
                               @QueryParam("localId") Integer localId) {
        try {
            if (dto == null) {
                return Response.status(Response.Status.BAD_REQUEST)
                    .entity(ApiResponse.error("BODY_REQUERIDO", "Debe enviar los datos a modificar"))
                    .build();
            }
            return parametrosService.actualizar(localDeAmbito(localId), clave, dto)
                .map(p -> Response.ok(ApiResponse.success(p, "Parámetro actualizado exitosamente")).build())
                .orElseGet(() -> noEncontrado(clave));
        } catch (ParametroException e) {
            return error(e);
        }
    }

    @DELETE
    @Path("/{clave}")
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {ADMIN_PARAMETROS})
    public Response eliminar(@PathParam("clave") String clave, @QueryParam("localId") Integer localId) {
        try {
            if (!parametrosService.eliminar(localDeAmbito(localId), clave)) {
                return noEncontrado(clave);
            }
            return Response.ok(ApiResponse.success(null, "Parámetro eliminado exitosamente")).build();
        } catch (ParametroException e) {
            return error(e);
        }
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

    private Response noEncontrado(String clave) {
        return Response.status(Response.Status.NOT_FOUND)
            .entity(ApiResponse.error("NO_ENCONTRADO", "Parámetro no encontrado: " + clave))
            .build();
    }

    private Response error(ParametroException e) {
        return Response.status(e.getStatus())
            .entity(ApiResponse.error(e.getCodigo(), e.getMessage()))
            .build();
    }
}
