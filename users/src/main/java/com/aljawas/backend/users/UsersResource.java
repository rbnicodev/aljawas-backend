package com.aljawas.backend.users;

import com.aljawas.backend.users.service.UsuarioException;
import com.aljawas.backend.users.service.UsuarioService;
import com.aljawas.backend.users.dto.ActualizarUsuarioDto;
import com.aljawas.backend.users.dto.BalanceDto;
import com.aljawas.backend.users.dto.CrearUsuarioDto;
import com.aljawas.backend.users.dto.UsuarioResponseDto;
import com.aljawas.backend.users.dto.ApiResponse;
import com.aljawas.backend.users.model.Usuario;
import com.aljawas.backend.auth.annotation.Secure;
import static com.aljawas.backend.auth.annotation.Permisos.*;
import com.aljawas.backend.auth.filter.JwtFilter;
import com.aljawas.backend.auth.filter.JwtSecurityContext;
import com.aljawas.backend.auth.dto.JwtPayload;
import com.aljawas.backend.auth.service.TokenContrasenaService;
import com.aljawas.backend.mail.EmailException;
import jakarta.inject.Inject;
import org.jboss.logging.Logger;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.SecurityContext;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Path("/api/users")
public class UsersResource {
    
    @Inject
    private UsuarioService usuarioService;

    @Inject
    TokenContrasenaService tokenContrasenaService;

    private static final Logger log = Logger.getLogger(UsersResource.class);
    
    @Context
    private SecurityContext securityContext;
    
    /**
     * GET /api/users - Listar usuarios visibles para el llamante (ver UsuarioService.obtenerVisiblesPara)
     */
    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {USERS_LISTAR})
    public Response listarUsuarios() {
        try {
            JwtSecurityContext.JwtPrincipal solicitante = solicitante();
            List<Usuario> usuarios = usuarioService.obtenerVisiblesPara(
                solicitante.getUserId(), solicitante.getLocalId(),
                Boolean.TRUE.equals(solicitante.isGod()), gestionaUsuarios());
            List<UsuarioResponseDto> dtos = usuarios.stream()
                .map(usuarioService::convertirADto)
                .collect(Collectors.toList());
            
            return Response.ok(ApiResponse.success(dtos, "Usuarios obtenidos exitosamente")).build();
        } catch (Exception e) {
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                .entity(ApiResponse.error("INTERNAL_ERROR", "Error al obtener usuarios: " + e.getMessage()))
                .build();
        }
    }
    
    /**
     * GET /api/users/{id} - Obtener detalles de un usuario visible para el llamante.
     * Si no es visible se responde 404 para no revelar su existencia.
     */
    @GET
    @Path("/{id}")
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {USERS_LISTAR})
    public Response obtenerUsuario(@PathParam("id") Integer id) {
        try {
            JwtSecurityContext.JwtPrincipal solicitante = solicitante();
            Usuario usuario = usuarioService.obtenerPorId(id).orElse(null);
            if (usuario == null || !usuario.getActivo()
                || !usuarioService.esVisiblePara(usuario, solicitante.getUserId(), solicitante.getLocalId(),
                    Boolean.TRUE.equals(solicitante.isGod()), gestionaUsuarios())) {
                return Response.status(Response.Status.NOT_FOUND)
                    .entity(ApiResponse.error("NOT_FOUND", "Usuario no encontrado"))
                    .build();
            }
            
            UsuarioResponseDto dto = usuarioService.convertirADto(usuario);
            return Response.ok(ApiResponse.success(dto, "Usuario obtenido exitosamente")).build();
            
        } catch (Exception e) {
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                .entity(ApiResponse.error("INTERNAL_ERROR", "Error al obtener usuario: " + e.getMessage()))
                .build();
        }
    }

    private JwtSecurityContext.JwtPrincipal solicitante() {
        return (JwtSecurityContext.JwtPrincipal) securityContext.getUserPrincipal();
    }

    private boolean gestionaUsuarios() {
        return securityContext.isUserInRole(ADMIN_USUARIOS);
    }
    
    /**
     * GET /api/users/{id}/balance - Deuda pendiente del usuario (para módulo PAGOS).
     * Requiere payments.listar; solo sobre usuarios de su local (god: cualquiera).
     */
    @GET
    @Path("/{id}/balance")
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {PAYMENTS_LISTAR})
    public Response obtenerBalance(@PathParam("id") Integer id) {
        try {
            verificarAlcance(usuarioService.cargar(id), solicitante());
            
            BalanceDto balanceDto = new BalanceDto(id, usuarioService.deudaPendiente(id), "EUR", LocalDateTime.now());
            
            return Response.ok(ApiResponse.success(balanceDto, "Balance obtenido exitosamente")).build();
            
        } catch (UsuarioException e) {
            return error(e);
        } catch (Exception e) {
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                .entity(ApiResponse.error("INTERNAL_ERROR", "Error al obtener balance: " + e.getMessage()))
                .build();
        }
    }
    
    /**
     * GET /api/users/{id}/balance-history - Facturas del usuario ya pagadas por completo
     */
    @GET
    @Path("/{id}/balance-history")
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {PAYMENTS_LISTAR})
    public Response historialBalance(@PathParam("id") Integer id) {
        try {
            verificarAlcance(usuarioService.cargar(id), solicitante());
            return Response.ok(ApiResponse.success(usuarioService.facturasPagadas(id),
                "Historial de facturas pagadas obtenido exitosamente")).build();
        } catch (UsuarioException e) {
            return error(e);
        } catch (Exception e) {
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                .entity(ApiResponse.error("INTERNAL_ERROR", "Error al obtener historial: " + e.getMessage()))
                .build();
        }
    }

    /**
     * POST /api/users - Alta de usuario. Un administrador crea en su local; el god debe indicar localId.
     */
    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {USERS_CREAR})
    public Response crearUsuario(CrearUsuarioDto dto) {
        try {
            if (dto == null) {
                return Response.status(Response.Status.BAD_REQUEST)
                    .entity(ApiResponse.error("BODY_REQUERIDO", "Debe enviar los datos del usuario"))
                    .build();
            }
            Usuario usuario = usuarioService.crearPorAdmin(dto, localDeEscritura(solicitante(), dto.localId()));
            try {
                tokenContrasenaService.enviarEnlaceAlta(usuario.getId(), usuario.getNombre(),
                    usuario.getEmail(), usuario.getLocalId());
            } catch (EmailException e) {
                log.error("Usuario creado pero no se pudo enviar el email de alta", e);
            }
            return Response.status(Response.Status.CREATED)
                .entity(ApiResponse.success(usuarioService.convertirADto(usuario), "Usuario creado exitosamente"))
                .build();
        } catch (UsuarioException e) {
            return error(e);
        } catch (Exception e) {
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                .entity(ApiResponse.error("INTERNAL_ERROR", "Error al crear usuario: " + e.getMessage()))
                .build();
        }
    }

    /**
     * PUT /api/users/{id} - Edición parcial de un usuario del local del solicitante (o cualquiera, si es god)
     */
    @PUT
    @Path("/{id}")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {USERS_EDITAR})
    public Response actualizarUsuario(@PathParam("id") Integer id, ActualizarUsuarioDto dto) {
        try {
            JwtSecurityContext.JwtPrincipal solicitante = solicitante();
            verificarAlcance(usuarioService.cargar(id), solicitante);
            if (dto == null) {
                return Response.status(Response.Status.BAD_REQUEST)
                    .entity(ApiResponse.error("BODY_REQUERIDO", "Debe enviar los datos a modificar"))
                    .build();
            }
            if (Boolean.FALSE.equals(dto.activo()) && id.equals(solicitante.getUserId())) {
                throw new UsuarioException(Response.Status.BAD_REQUEST, "AUTO_DESACTIVACION",
                    "No puedes desactivar tu propio usuario");
            }
            Usuario usuario = usuarioService.actualizarPorAdmin(id, dto);
            return Response.ok(ApiResponse.success(usuarioService.convertirADto(usuario),
                "Usuario actualizado exitosamente")).build();
        } catch (UsuarioException e) {
            return error(e);
        } catch (Exception e) {
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                .entity(ApiResponse.error("INTERNAL_ERROR", "Error al actualizar usuario: " + e.getMessage()))
                .build();
        }
    }

    /**
     * DELETE /api/users/{id} - Baja lógica (activo = false). Conserva facturas y pagos.
     */
    @DELETE
    @Path("/{id}")
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {USERS_ELIMINAR})
    public Response eliminarUsuario(@PathParam("id") Integer id) {
        try {
            JwtSecurityContext.JwtPrincipal solicitante = solicitante();
            verificarAlcance(usuarioService.cargar(id), solicitante);
            if (id.equals(solicitante.getUserId())) {
                throw new UsuarioException(Response.Status.BAD_REQUEST, "AUTO_ELIMINACION",
                    "No puedes eliminar tu propio usuario");
            }
            usuarioService.desactivar(id);
            return Response.ok(ApiResponse.success(null, "Usuario eliminado exitosamente")).build();
        } catch (UsuarioException e) {
            return error(e);
        } catch (Exception e) {
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                .entity(ApiResponse.error("INTERNAL_ERROR", "Error al eliminar usuario: " + e.getMessage()))
                .build();
        }
    }

    /** Un administrador solo gestiona usuarios de su local; el god indica el localId al crear. */
    private Integer localDeEscritura(JwtSecurityContext.JwtPrincipal solicitante, Integer localIdSolicitado) {
        if (Boolean.TRUE.equals(solicitante.isGod())) {
            if (localIdSolicitado == null) {
                throw new UsuarioException(Response.Status.BAD_REQUEST, "LOCAL_REQUERIDO",
                    "El usuario god debe indicar localId");
            }
            return localIdSolicitado;
        }
        if (localIdSolicitado != null && !localIdSolicitado.equals(solicitante.getLocalId())) {
            throw new UsuarioException(Response.Status.FORBIDDEN, "LOCAL_NO_PERMITIDO",
                "Solo puedes gestionar usuarios de tu local");
        }
        return solicitante.getLocalId();
    }

    /** Un usuario de otro local responde como inexistente (404), igual que en GET /{id}. */
    private void verificarAlcance(Usuario usuario, JwtSecurityContext.JwtPrincipal solicitante) {
        if (Boolean.TRUE.equals(solicitante.isGod())) {
            return;
        }
        if (solicitante.getLocalId() == null || !solicitante.getLocalId().equals(usuario.getLocalId())) {
            throw new UsuarioException(Response.Status.NOT_FOUND, "NOT_FOUND", "Usuario no encontrado");
        }
    }

    private Response error(UsuarioException e) {
        return Response.status(e.getStatus())
            .entity(ApiResponse.error(e.getCodigo(), e.getMessage()))
            .build();
    }

    @GET
    @Path("/health")
    @Produces(MediaType.APPLICATION_JSON)
    public String health() {
        return "{\"status\":\"healthy\"}";
    }
}
