package com.aljawas.backend.users;

import org.jboss.resteasy.reactive.ResponseStatus;
import com.aljawas.backend.shared.error.ApiException;
import com.aljawas.backend.users.service.UsuarioException;
import com.aljawas.backend.users.service.UsuarioService;
import com.aljawas.backend.users.dto.ActualizarUsuarioDto;
import com.aljawas.backend.users.dto.CrearUsuarioDto;
import com.aljawas.backend.users.dto.MisDatosDto;
import com.aljawas.backend.users.dto.UsuarioResponseDto;
import com.aljawas.backend.shared.ApiResponse;
import com.aljawas.backend.shared.paginacion.Pagina;
import com.aljawas.backend.shared.paginacion.PeticionPagina;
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
    public ApiResponse<List<UsuarioResponseDto>> listarUsuarios(@QueryParam("page") Integer page, @QueryParam("pageSize") Integer pageSize,
                                                                @QueryParam("bajas") Boolean bajas, @QueryParam("localId") Integer localId) {
        JwtSecurityContext.JwtPrincipal solicitante = solicitante();
        boolean god = Boolean.TRUE.equals(solicitante.isGod());
        List<Usuario> usuarios = usuarioService.obtenerVisiblesPara(
            solicitante.getUserId(), god ? localId : solicitante.getLocalId(), god, gestionaUsuarios(),
            !Boolean.TRUE.equals(bajas));
        // Paginación en memoria: la visibilidad se decide en Java y un local tiene pocos usuarios
        Pagina<Usuario> pagina = Pagina.de(usuarios, PeticionPagina.de(page, pageSize));
        return ApiResponse.paginada(new Pagina<>(usuarioService.convertirADtos(pagina.items()), pagina.total(),
            pagina.page(), pagina.pageSize()), "Usuarios obtenidos exitosamente");
    }
    
    /**
     * GET /api/users/me - Ficha completa del propio usuario (incluidos sus datos personales de socio).
     */
    @GET
    @Path("/me")
    @Produces(MediaType.APPLICATION_JSON)
    @Secure
    public ApiResponse<UsuarioResponseDto> misDatos() {
        return ApiResponse.success(usuarioService.convertirADto(usuarioService.cargar(solicitante().getUserId())),
            "Datos obtenidos");
    }

    /**
     * PUT /api/users/me - El propio socio edita su nombre y datos personales. No puede cambiar email, nº de socio,
     * perfil ni fecha de alta.
     */
    @PUT
    @Path("/me")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    @Secure
    public ApiResponse<UsuarioResponseDto> actualizarMisDatos(MisDatosDto dto) {
        if (dto == null) {
            throw new ApiException(Response.Status.BAD_REQUEST, "BODY_REQUERIDO", "Debe enviar los datos a modificar");
        }
        Usuario usuario = usuarioService.actualizarMisDatos(solicitante().getUserId(), dto);
        return ApiResponse.success(usuarioService.convertirADto(usuario), "Datos actualizados");
    }

    /**
     * GET /api/users/{id} - Obtener detalles de un usuario visible para el llamante.
     * Si no es visible se responde 404 para no revelar su existencia.
     */
    @GET
    @Path("/{id}")
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {USERS_LISTAR})
    public ApiResponse<UsuarioResponseDto> obtenerUsuario(@PathParam("id") Integer id) {
        JwtSecurityContext.JwtPrincipal solicitante = solicitante();
        Usuario usuario = usuarioService.obtenerPorId(id).orElse(null);
        // Un dado de baja solo lo ve quien gestiona usuarios (para consultarlo o readmitirlo)
        if (usuario == null || (!usuario.getActivo() && !gestionaUsuarios() && !Boolean.TRUE.equals(solicitante.isGod()))
            || !usuarioService.esVisiblePara(usuario, solicitante.getUserId(), solicitante.getLocalId(),
                Boolean.TRUE.equals(solicitante.isGod()), gestionaUsuarios())) {
            throw new ApiException(Response.Status.NOT_FOUND, "NO_ENCONTRADO", "Usuario no encontrado");
        }
        
        UsuarioResponseDto dto = usuarioService.convertirADto(usuario);
        return ApiResponse.success(dto, "Usuario obtenido exitosamente");
    }

    private JwtSecurityContext.JwtPrincipal solicitante() {
        return (JwtSecurityContext.JwtPrincipal) securityContext.getUserPrincipal();
    }

    private boolean gestionaUsuarios() {
        return securityContext.isUserInRole(ADMIN_USUARIOS);
    }
    
    /**
     * POST /api/users - Alta de usuario. Un administrador crea en su local; el god debe indicar localId.
     */
    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {USERS_CREAR})
    @ResponseStatus(201)
    public ApiResponse<UsuarioResponseDto> crearUsuario(CrearUsuarioDto dto) {
        if (dto == null) {
            throw new ApiException(Response.Status.BAD_REQUEST, "BODY_REQUERIDO", "Debe enviar los datos del usuario");
        }
        Usuario usuario = usuarioService.crearPorAdmin(dto, localDeEscritura(solicitante(), dto.localId()));
        try {
            tokenContrasenaService.enviarEnlaceAlta(usuario.getId(), usuario.getNombre(),
                usuario.getEmail(), usuario.getLocalId());
        } catch (EmailException e) {
            log.error("Usuario creado pero no se pudo enviar el email de alta", e);
        }
        return ApiResponse.success(usuarioService.convertirADto(usuario), "Usuario creado exitosamente");
    }

    /**
     * PUT /api/users/{id} - Edición parcial de un usuario del local del solicitante (o cualquiera, si es god)
     */
    @PUT
    @Path("/{id}")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {USERS_EDITAR})
    public ApiResponse<UsuarioResponseDto> actualizarUsuario(@PathParam("id") Integer id, ActualizarUsuarioDto dto) {
        JwtSecurityContext.JwtPrincipal solicitante = solicitante();
        verificarAlcance(usuarioService.cargar(id), solicitante);
        if (dto == null) {
            throw new ApiException(Response.Status.BAD_REQUEST, "BODY_REQUERIDO", "Debe enviar los datos a modificar");
        }
        if (Boolean.FALSE.equals(dto.activo()) && id.equals(solicitante.getUserId())) {
            throw new UsuarioException(Response.Status.BAD_REQUEST, "AUTO_DESACTIVACION",
                "No puedes desactivar tu propio usuario");
        }
        Usuario usuario = usuarioService.actualizarPorAdmin(id, dto);
        return ApiResponse.success(usuarioService.convertirADto(usuario),
            "Usuario actualizado exitosamente");
    }

    /**
     * DELETE /api/users/{id} - Baja lógica (activo = false). Conserva sus movimientos de tesorería.
     */
    @DELETE
    @Path("/{id}")
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {USERS_ELIMINAR})
    public ApiResponse<Void> eliminarUsuario(@PathParam("id") Integer id) {
        JwtSecurityContext.JwtPrincipal solicitante = solicitante();
        verificarAlcance(usuarioService.cargar(id), solicitante);
        if (id.equals(solicitante.getUserId())) {
            throw new UsuarioException(Response.Status.BAD_REQUEST, "AUTO_ELIMINACION",
                "No puedes eliminar tu propio usuario");
        }
        usuarioService.desactivar(id);
        return ApiResponse.success(null, "Usuario eliminado exitosamente");
    }

    /**
     * POST /api/users/{id}/enlace-acceso - Vuelve a enviar el email para que el socio ponga su contraseña
     * (si no le llegó o caducó el enlace). Vale también para recuperar el acceso.
     */
    @POST
    @Path("/{id}/enlace-acceso")
    @Secure(permissions = {USERS_CREAR, USERS_EDITAR})
    public void reenviarEnlace(@PathParam("id") Integer id) {
        Usuario usuario = usuarioService.cargar(id);
        verificarAlcance(usuario, solicitante());
        if (!usuario.getActivo()) {
            throw new UsuarioException(Response.Status.CONFLICT, "USUARIO_DE_BAJA", "El socio está dado de baja");
        }
        try {
            tokenContrasenaService.enviarEnlaceAlta(usuario.getId(), usuario.getNombre(), usuario.getEmail(),
                usuario.getLocalId());
        } catch (EmailException e) {
            log.error("No se pudo reenviar el enlace de acceso", e);
            throw new UsuarioException(Response.Status.SERVICE_UNAVAILABLE, "EMAIL_NO_ENVIADO",
                "No se ha podido enviar el email. Inténtalo más tarde.");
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
            throw new UsuarioException(Response.Status.NOT_FOUND, "NO_ENCONTRADO", "Usuario no encontrado");
        }
    }
}
