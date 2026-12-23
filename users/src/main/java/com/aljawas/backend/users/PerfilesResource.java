package com.aljawas.backend.users;

import java.util.List;
import com.aljawas.backend.auth.annotation.Secure;
import com.aljawas.backend.auth.filter.JwtSecurityContext;
import com.aljawas.backend.shared.ApiResponse;
import com.aljawas.backend.users.dto.PerfilDto;
import com.aljawas.backend.users.service.UsuarioException;
import com.aljawas.backend.users.service.UsuarioService;
import jakarta.inject.Inject;
import com.aljawas.backend.users.dto.GuardarPerfilDto;
import com.aljawas.backend.users.service.PerfilesService;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.PathParam;
import org.jboss.resteasy.reactive.ResponseStatus;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;

import static com.aljawas.backend.auth.annotation.Permisos.ADMIN_PERFILES;
import static com.aljawas.backend.auth.annotation.Permisos.ADMIN_USUARIOS;

/**
 * Perfiles del local: se asignan a los socios y el administrador los compone con funciones.
 * El admin ve los de su local; el god los de cualquiera indicando localId, solo en lectura: si pudiera
 * cambiarlos, podría dejar un local sin administrador y nombrarse a sí mismo.
 */
@Path("/api/perfiles")
public class PerfilesResource {

    @Inject
    UsuarioService usuarioService;

    @Context
    private SecurityContext securityContext;

    @Inject
    PerfilesService perfiles;

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {ADMIN_USUARIOS, ADMIN_PERFILES}, god = true)
    public ApiResponse<List<PerfilDto>> listar(@QueryParam("localId") Integer localId) {
        JwtSecurityContext.JwtPrincipal solicitante =
            (JwtSecurityContext.JwtPrincipal) securityContext.getUserPrincipal();
        Integer ambito = localDeAmbito(solicitante, localId);
        return ApiResponse.success(usuarioService.listarPerfiles(ambito),
            "Perfiles obtenidos exitosamente");
    }

    /** POST /api/perfiles - Nuevo perfil combinando funciones: roles del local (los de serie y los propios). */
    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {ADMIN_PERFILES})
    @ResponseStatus(201)
    public ApiResponse<PerfilDto> crear(@QueryParam("localId") Integer localId, GuardarPerfilDto dto) {
        return ApiResponse.success(perfiles.crear(localDeAmbito(solicitante(), localId), cuerpo(dto)), "Perfil creado");
    }

    /** PUT /api/perfiles/{id} - Cambia nombre, descripción o funciones. Los socios con el perfil lo notan al renovar sesión. */
    @PUT
    @Path("/{id}")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {ADMIN_PERFILES})
    public ApiResponse<PerfilDto> actualizar(@PathParam("id") Integer id, @QueryParam("localId") Integer localId,
                                            GuardarPerfilDto dto) {
        JwtSecurityContext.JwtPrincipal p = solicitante();
        return ApiResponse.success(perfiles.actualizar(localDeAmbito(p, localId), id, cuerpo(dto), p.getUserId()),
            "Perfil actualizado");
    }

    /** DELETE /api/perfiles/{id} - Solo perfiles creados por el local y sin socios activos. */
    @DELETE
    @Path("/{id}")
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {ADMIN_PERFILES})
    public ApiResponse<Void> eliminar(@PathParam("id") Integer id, @QueryParam("localId") Integer localId) {
        perfiles.eliminar(localDeAmbito(solicitante(), localId), id);
        return ApiResponse.success(null, "Perfil eliminado");
    }

    private JwtSecurityContext.JwtPrincipal solicitante() {
        return (JwtSecurityContext.JwtPrincipal) securityContext.getUserPrincipal();
    }

    private static GuardarPerfilDto cuerpo(GuardarPerfilDto dto) {
        if (dto == null) {
            throw new UsuarioException(Response.Status.BAD_REQUEST, "BODY_REQUERIDO", "Debe enviar los datos del perfil");
        }
        return dto;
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
