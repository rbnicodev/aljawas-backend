package com.aljawas.backend.users;

import com.aljawas.backend.auth.annotation.Secure;
import com.aljawas.backend.auth.filter.JwtSecurityContext;
import com.aljawas.backend.users.dto.ApiResponse;
import com.aljawas.backend.users.dto.PerfilDto;
import com.aljawas.backend.users.service.UsuarioException;
import com.aljawas.backend.users.service.UsuarioService;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;

import static com.aljawas.backend.auth.annotation.Permisos.ADMIN_USUARIOS;

/**
 * Perfiles activos del local. Se usan para asignar perfil a los usuarios.
 * El admin ve los de su local; el god debe indicar localId.
 */
@Path("/api/perfiles")
public class PerfilesResource {

    @Inject
    UsuarioService usuarioService;

    @Context
    private SecurityContext securityContext;

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {ADMIN_USUARIOS})
    public Response listar(@QueryParam("localId") Integer localId) {
        try {
            JwtSecurityContext.JwtPrincipal solicitante =
                (JwtSecurityContext.JwtPrincipal) securityContext.getUserPrincipal();
            Integer ambito = localDeAmbito(solicitante, localId);
            return Response.ok(ApiResponse.success(usuarioService.listarPerfiles(ambito),
                "Perfiles obtenidos exitosamente")).build();
        } catch (UsuarioException e) {
            return Response.status(e.getStatus())
                .entity(ApiResponse.error(e.getCodigo(), e.getMessage()))
                .build();
        }
    }

    private Integer localDeAmbito(JwtSecurityContext.JwtPrincipal solicitante, Integer localIdSolicitado) {
        if (Boolean.TRUE.equals(solicitante.isGod())) {
            if (localIdSolicitado == null) {
                throw new UsuarioException(Response.Status.BAD_REQUEST, "LOCAL_REQUERIDO",
                    "El usuario god debe indicar localId");
            }
            return localIdSolicitado;
        }
        if (localIdSolicitado != null && !localIdSolicitado.equals(solicitante.getLocalId())) {
            throw new UsuarioException(Response.Status.FORBIDDEN, "LOCAL_NO_PERMITIDO",
                "Solo puedes consultar perfiles de tu local");
        }
        return solicitante.getLocalId();
    }
}
