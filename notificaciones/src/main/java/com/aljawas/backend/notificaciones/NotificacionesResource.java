package com.aljawas.backend.notificaciones;

import com.aljawas.backend.auth.annotation.Secure;
import com.aljawas.backend.auth.filter.JwtSecurityContext.JwtPrincipal;
import com.aljawas.backend.notificaciones.dto.ConfiguracionPushDto;
import com.aljawas.backend.notificaciones.dto.DispositivoPushDto;
import com.aljawas.backend.notificaciones.dto.EndpointPushDto;
import com.aljawas.backend.notificaciones.dto.PreferenciaPushDto;
import com.aljawas.backend.notificaciones.service.ClavesPush;
import com.aljawas.backend.notificaciones.service.DispositivosPush;
import com.aljawas.backend.notificaciones.service.NotificacionesService;
import com.aljawas.backend.shared.ApiResponse;
import com.aljawas.backend.shared.error.ApiException;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;

import java.util.Arrays;
import java.util.List;
import java.util.Set;

/** Notificaciones push de cada socio en sus dispositivos. */
@Path("/api/notificaciones")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class NotificacionesResource {

    @Inject
    ClavesPush claves;

    @Inject
    DispositivosPush dispositivos;

    @Inject
    NotificacionesService notificaciones;

    @Context
    SecurityContext securityContext;

    /** GET /api/notificaciones - Si el servidor las ofrece y la clave pública para suscribirse. */
    @GET
    @Secure
    public ApiResponse<ConfiguracionPushDto> configuracionNotificaciones() {
        return ApiResponse.success(new ConfiguracionPushDto(claves.disponibles(), claves.publica()), "Notificaciones");
    }

    /**
     * PUT /api/notificaciones/dispositivo - Activa este dispositivo o cambia qué recibe. Se puede repetir: la app lo
     * hace al abrirse para tenerlo al día. Devuelve los tipos que el usuario puede recibir.
     */
    @PUT
    @Path("/dispositivo")
    @Secure
    public ApiResponse<List<PreferenciaPushDto>> registrarDispositivo(DispositivoPushDto dto) {
        if (!claves.disponibles()) {
            throw new ApiException(Response.Status.SERVICE_UNAVAILABLE, "PUSH_NO_DISPONIBLE",
                "El servidor no tiene activadas las notificaciones");
        }
        JwtPrincipal yo = principal();
        Set<TipoNotificacion> silenciados = dispositivos.registrar(yo.getUserId(), dto);
        return ApiResponse.success(Arrays.stream(TipoNotificacion.values()).filter(t -> t.permiso == null || yo.tienePermiso(t.permiso))
            .map(t -> new PreferenciaPushDto(t, !silenciados.contains(t))).toList(), "Dispositivo registrado");
    }

    /** POST /api/notificaciones/dispositivo/baja - Este dispositivo deja de recibirlas (al apagarlas o cerrar sesión). */
    @POST
    @Path("/dispositivo/baja")
    @Secure
    public void quitarDispositivo(EndpointPushDto dto) {
        dispositivos.quitar(principal().getUserId(), endpoint(dto));
    }

    /** POST /api/notificaciones/prueba - Manda una de prueba a este dispositivo. */
    @POST
    @Path("/prueba")
    @Secure
    public void probarNotificacion(EndpointPushDto dto) {
        if (!notificaciones.probar(principal().getUserId(), endpoint(dto))) {
            throw new ApiException(Response.Status.SERVICE_UNAVAILABLE, "PUSH_NO_ENVIADO",
                "No se ha podido enviar. Desactiva las notificaciones y vuelve a activarlas");
        }
    }

    private static String endpoint(EndpointPushDto dto) {
        if (dto == null || dto.endpoint() == null) {
            throw new ApiException(Response.Status.BAD_REQUEST, "CAMPO_REQUERIDO", "Falta el dispositivo");
        }
        return dto.endpoint();
    }

    private JwtPrincipal principal() {
        return (JwtPrincipal) securityContext.getUserPrincipal();
    }
}
