package com.aljawas.backend.locales;

import org.jboss.logging.Logger;
import org.jboss.resteasy.reactive.ResponseStatus;
import com.aljawas.backend.shared.error.ApiException;
import com.aljawas.backend.auth.annotation.Secure;
import com.aljawas.backend.auth.filter.DetalleAuditoria;
import com.aljawas.backend.auth.service.TokenContrasenaService;
import com.aljawas.backend.locales.dto.AdministradorDto;
import com.aljawas.backend.locales.dto.CreateLocalDto;
import com.aljawas.backend.locales.dto.EstadoAdministradorDto;
import com.aljawas.backend.mail.EmailException;
import com.aljawas.backend.users.model.Usuario;
import com.aljawas.backend.users.service.AdministradorLocalService;
import com.aljawas.backend.users.service.AdministradorLocalService.EstadoAdministrador;
import com.aljawas.backend.locales.dto.DatosLocalDto;
import com.aljawas.backend.locales.dto.LocalResponseDto;
import com.aljawas.backend.locales.model.Local;
import com.aljawas.backend.locales.service.LocalService;
import com.aljawas.backend.shared.ApiResponse;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.SecurityContext;
import com.aljawas.backend.auth.filter.JwtSecurityContext;
import com.aljawas.backend.locales.dto.DatosAsociacionDto;
import static com.aljawas.backend.auth.annotation.Permisos.ADMIN_PARAMETROS;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Gestión de locales. Solo el usuario god puede administrarlos; el administrador de cada local edita los datos
 * de su asociación en /mio.
 */
@Path("/api/locales")
public class LocalResource {

    @Inject
    LocalService localService;

    @Inject
    AdministradorLocalService administradores;

    @Inject
    TokenContrasenaService enlaces;

    @Inject
    DetalleAuditoria auditoria;

    private static final Logger log = Logger.getLogger(LocalResource.class);

    @Context
    SecurityContext securityContext;

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(godOnly = true)
    public ApiResponse<List<LocalResponseDto>> listarLocales() {
        List<LocalResponseDto> dtos = localService.obtenerTodos().stream()
            .map(localService::convertirADto)
            .collect(Collectors.toList());
        return ApiResponse.success(dtos, "Locales obtenidos exitosamente");
    }

    @GET
    @Path("/{id}")
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(godOnly = true)
    public ApiResponse<LocalResponseDto> obtenerLocal(@PathParam("id") Integer id) {
        return localService.obtenerPorId(id)
            .map(local -> ApiResponse.success(
                localService.convertirADto(local), "Local obtenido exitosamente"))
            .orElseThrow(() -> noEncontrado(id));
    }

    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(godOnly = true)
    @ResponseStatus(201)
    public ApiResponse<LocalResponseDto> crearLocal(@Valid CreateLocalDto dto) {
        try {
            LocalService.LocalNuevo nuevo = localService.crearConAdministrador(dto);
            auditoria.cambio(null, dto.getCodigo());
            boolean enviado = nuevo.administrador() == null || enviarEnlace(nuevo.administrador());
            return ApiResponse.success(localService.convertirADto(nuevo.local()), enviado ? "Local creado exitosamente"
                : "Local creado, pero no se ha podido enviar el email a su administrador: vuelve a invitarlo");
        } catch (IllegalStateException e) {
            throw new ApiException(Response.Status.CONFLICT, "CONFLICTO", e.getMessage());
        }
    }

    @PUT
    @Path("/{id}")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(godOnly = true)
    public ApiResponse<LocalResponseDto> actualizarLocal(@PathParam("id") Integer id, @Valid DatosLocalDto dto) {
        return localService.actualizar(id, dto)
            .map(local -> ApiResponse.success(
                localService.convertirADto(local), "Local actualizado exitosamente"))
            .orElseThrow(() -> noEncontrado(id));
    }

    @DELETE
    @Path("/{id}")
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(godOnly = true)
    public ApiResponse<Void> desactivarLocal(@PathParam("id") Integer id) {
        if (!localService.desactivar(id)) {
            throw noEncontrado(id);
        }
        return ApiResponse.success(null, "Local desactivado exitosamente");
    }

    /** POST /api/locales/{id}/reactivar - Vuelve a abrir un local desactivado, con todo lo que tenía. */
    @POST
    @Path("/{id}/reactivar")
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(godOnly = true)
    @ResponseStatus(200)
    public ApiResponse<LocalResponseDto> reactivarLocal(@PathParam("id") Integer id) {
        return localService.reactivar(id)
            .map(local -> ApiResponse.success(localService.convertirADto(local), "Local reactivado"))
            .orElseThrow(() -> noEncontrado(id));
    }

    /** GET /api/locales/{id}/administrador - Si el local tiene quien lo administre, y su nombre y email. */
    @GET
    @Path("/{id}/administrador")
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(godOnly = true)
    public ApiResponse<EstadoAdministradorDto> estadoAdministrador(@PathParam("id") Integer id) {
        localService.obtenerPorId(id).orElseThrow(() -> noEncontrado(id));
        return ApiResponse.success(estadoDe(id), "Administración del local");
    }

    /**
     * PUT /api/locales/{id}/administrador - Nombra al administrador de un local que no tiene ninguno con acceso y le
     * envía el enlace para entrar. Repetirlo reenvía la invitación o la cambia de persona. Si ya hay un administrador
     * con acceso, LOCAL_CON_ADMINISTRADOR (409): los demás los nombra él desde su local.
     */
    @PUT
    @Path("/{id}/administrador")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(godOnly = true)
    public ApiResponse<EstadoAdministradorDto> nombrarAdministrador(@PathParam("id") Integer id,
                                                                    @Valid @NotNull AdministradorDto dto) {
        localService.obtenerPorId(id).orElseThrow(() -> noEncontrado(id));
        Usuario administrador = administradores.nombrar(id, dto.nombre(), dto.email());
        EstadoAdministradorDto actual = estadoDe(id);
        EstadoAdministrador estado = actual.estado();
        if (estado == EstadoAdministrador.PENDIENTE && !enviarEnlace(administrador)) {
            throw new ApiException(Response.Status.SERVICE_UNAVAILABLE, "EMAIL_NO_ENVIADO",
                "No se ha podido enviar el email. Inténtalo más tarde.");
        }
        return ApiResponse.success(actual, estado == EstadoAdministrador.PENDIENTE
            ? "Invitación enviada" : "Ya es administrador del local");
    }

    private EstadoAdministradorDto estadoDe(Integer id) {
        return new EstadoAdministradorDto(administradores.estado(id), administradores.contactos(id));
    }

    private boolean enviarEnlace(Usuario administrador) {
        try {
            enlaces.enviarEnlaceAlta(administrador.getId(), administrador.getNombre(), administrador.getEmail(),
                administrador.getLocalId());
            return true;
        } catch (EmailException e) {
            log.error("No se pudo enviar el enlace de acceso al administrador del local", e);
            return false;
        }
    }

    /** GET /api/locales/mio - Datos del local (asociación) del administrador que llama. */
    @GET
    @Path("/mio")
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {ADMIN_PARAMETROS})
    public ApiResponse<LocalResponseDto> miLocal() {
        Integer id = localDelSolicitante();
        return localService.obtenerPorId(id)
            .map(local -> ApiResponse.success(localService.convertirADto(local), "Local obtenido exitosamente"))
            .orElseThrow(() -> noEncontrado(id));
    }

    /** PUT /api/locales/mio - El administrador edita los datos de su asociación (nombre, domicilio, NIF, registro…). */
    @PUT
    @Path("/mio")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {ADMIN_PARAMETROS})
    public ApiResponse<LocalResponseDto> actualizarMiLocal(@Valid DatosAsociacionDto dto) {
        if (dto == null) {
            throw new ApiException(Response.Status.BAD_REQUEST, "BODY_REQUERIDO", "Debe enviar los datos del local");
        }
        Local local = localService.actualizarDatosAsociacion(localDelSolicitante(), dto);
        return ApiResponse.success(localService.convertirADto(local), "Datos del local actualizados");
    }

    private Integer localDelSolicitante() {
        JwtSecurityContext.JwtPrincipal p = (JwtSecurityContext.JwtPrincipal) securityContext.getUserPrincipal();
        if (p.getLocalId() == null) {
            throw new ApiException(Response.Status.BAD_REQUEST, "LOCAL_REQUERIDO",
                "El usuario god no tiene local: usa PUT /api/locales/{id}");
        }
        return p.getLocalId();
    }

    private ApiException noEncontrado(Integer id) {
        return new ApiException(Response.Status.NOT_FOUND, "NO_ENCONTRADO", "Local no encontrado: " + id);
    }
}
