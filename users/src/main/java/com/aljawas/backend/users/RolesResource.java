package com.aljawas.backend.users;

import com.aljawas.backend.auth.annotation.Secure;
import com.aljawas.backend.auth.filter.JwtSecurityContext.JwtPrincipal;
import com.aljawas.backend.shared.ApiResponse;
import com.aljawas.backend.users.dto.CapacidadDto;
import com.aljawas.backend.users.dto.GuardarRolDto;
import com.aljawas.backend.users.dto.RolDto;
import com.aljawas.backend.users.service.RolesService;
import com.aljawas.backend.users.service.UsuarioException;
import jakarta.inject.Inject;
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
import org.jboss.resteasy.reactive.ResponseStatus;

import java.util.List;

import static com.aljawas.backend.auth.annotation.Permisos.ADMIN_PERFILES;

/**
 * Roles del local: paquetes de permisos que se combinan en perfiles. Se editan marcando capacidades del catálogo.
 * El admin ve los de su local; el god los de cualquiera indicando localId, solo en lectura: si pudiera
 * cambiarlos, podría dejar un local sin administrador y nombrarse a sí mismo. Los cambios valen para cada socio al renovar su sesión.
 */
@Path("/api/roles")
@Produces(MediaType.APPLICATION_JSON)
public class RolesResource {

    @Inject
    RolesService roles;

    @Context
    SecurityContext securityContext;

    @GET
    @Secure(permissions = {ADMIN_PERFILES}, god = true)
    public ApiResponse<List<RolDto>> listar(@QueryParam("localId") Integer localId) {
        return ApiResponse.success(roles.listar(local(localId)), "Roles del local");
    }

    /** Lo que se puede marcar en un rol, agrupado por sección. */
    @GET
    @Path("/capacidades")
    @Secure(permissions = {ADMIN_PERFILES}, god = true)
    public ApiResponse<List<CapacidadDto>> capacidades() {
        return ApiResponse.success(RolesService.CATALOGO, "Capacidades");
    }

    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    @Secure(permissions = {ADMIN_PERFILES})
    @ResponseStatus(201)
    public ApiResponse<RolDto> crear(@QueryParam("localId") Integer localId, GuardarRolDto dto) {
        return ApiResponse.success(roles.crear(local(localId), cuerpo(dto), yo().getUserId()), "Rol creado");
    }

    @PUT
    @Path("/{id}")
    @Consumes(MediaType.APPLICATION_JSON)
    @Secure(permissions = {ADMIN_PERFILES})
    public ApiResponse<RolDto> actualizar(@PathParam("id") Integer id, @QueryParam("localId") Integer localId,
                                         GuardarRolDto dto) {
        return ApiResponse.success(roles.actualizar(local(localId), id, cuerpo(dto), yo().getUserId()), "Rol actualizado");
    }

    @DELETE
    @Path("/{id}")
    @Secure(permissions = {ADMIN_PERFILES})
    public ApiResponse<Void> eliminar(@PathParam("id") Integer id, @QueryParam("localId") Integer localId) {
        roles.eliminar(local(localId), id);
        return ApiResponse.success(null, "Rol eliminado");
    }

    private JwtPrincipal yo() {
        return (JwtPrincipal) securityContext.getUserPrincipal();
    }

    private static GuardarRolDto cuerpo(GuardarRolDto dto) {
        if (dto == null) {
            throw new UsuarioException(Response.Status.BAD_REQUEST, "BODY_REQUERIDO", "Debe enviar los datos del rol");
        }
        return dto;
    }

    private Integer local(Integer pedido) {
        JwtPrincipal p = yo();
        if (Boolean.TRUE.equals(p.isGod())) {
            if (pedido == null) {
                throw new UsuarioException(Response.Status.BAD_REQUEST, "LOCAL_REQUERIDO", "El usuario god debe indicar localId");
            }
            return pedido;
        }
        if (pedido != null && !pedido.equals(p.getLocalId())) {
            throw new UsuarioException(Response.Status.FORBIDDEN, "LOCAL_NO_PERMITIDO", "Solo puedes gestionar roles de tu local");
        }
        return p.getLocalId();
    }
}
