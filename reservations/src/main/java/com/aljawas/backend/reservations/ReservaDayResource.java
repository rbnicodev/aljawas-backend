package com.aljawas.backend.reservations;

import com.aljawas.backend.auth.annotation.Secure;
import com.aljawas.backend.auth.filter.JwtSecurityContext.JwtPrincipal;
import com.aljawas.backend.reservations.dto.CreateReservaDayDto;
import com.aljawas.backend.reservations.dto.ReservaDayResponseDto;
import com.aljawas.backend.reservations.model.ReservaDay;
import com.aljawas.backend.reservations.service.AvisosReserva;
import com.aljawas.backend.reservations.service.RecordatoriosLimpieza;
import com.aljawas.backend.reservations.service.ReservaDayService;
import com.aljawas.backend.mail.ResultadoEnvio;
import com.aljawas.backend.shared.ApiResponse;
import com.aljawas.backend.shared.error.ApiException;
import com.aljawas.backend.shared.paginacion.Pagina;
import com.aljawas.backend.shared.paginacion.PeticionPagina;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;
import org.jboss.resteasy.reactive.ResponseStatus;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;

import static com.aljawas.backend.auth.annotation.Permisos.*;

/**
 * Reservas de día completo del local: como mucho una por día y local.
 * Cada socio reserva, edita y cancela las suyas; con reservations.editar se gestionan las de cualquiera.
 */
@Path("/api/reservations/day")
@Produces(MediaType.APPLICATION_JSON)
public class ReservaDayResource {

    @Inject
    ReservaDayService reservaDayService;

    @Inject
    RecordatoriosLimpieza recordatorios;

    @Inject
    AvisosReserva avisos;

    @Context
    SecurityContext securityContext;

    /**
     * GET /api/reservations/day - Reservas activas del local. Con desde/hasta (YYYY-MM-DD, incluidos)
     * devuelve las de ese rango en orden de fecha, para pintar un calendario.
     */
    @GET
    @Secure(permissions = {RESERVATIONS_LISTAR})
    public ApiResponse<List<ReservaDayResponseDto>> listarReservas(@QueryParam("desde") String desde,
                                                                   @QueryParam("hasta") String hasta,
                                                                   @QueryParam("page") Integer page,
                                                                   @QueryParam("pageSize") Integer pageSize) {
        LocalDate inicio = fecha(desde);
        LocalDate fin = fecha(hasta);
        if (inicio != null && fin != null && fin.isBefore(inicio)) {
            throw new ApiException(Response.Status.BAD_REQUEST, "FECHA_INVALIDA", "hasta no puede ser anterior a desde");
        }
        return paginada(reservaDayService.pagina(localDelToken(), null, null, inicio, fin,
            PeticionPagina.de(page, pageSize)), "Reservas obtenidas exitosamente");
    }

    /**
     * GET /api/reservations/day/{id} - Obtener una reserva específica
     */
    @GET
    @Path("/{id}")
    @Secure(permissions = {RESERVATIONS_LISTAR})
    public ApiResponse<ReservaDayResponseDto> obtenerReserva(@PathParam("id") Integer id) {
        return ApiResponse.success(reservaDayService.convertirADto(reservaAccesible(id)), "Reserva obtenida exitosamente");
    }

    /**
     * GET /api/reservations/day/usuario/{usuarioId} - Reservas activas de un usuario
     */
    @GET
    @Path("/usuario/{usuarioId}")
    @Secure(permissions = {RESERVATIONS_LISTAR})
    public ApiResponse<List<ReservaDayResponseDto>> obtenerReservasUsuario(@PathParam("usuarioId") Integer usuarioId,
                                           @QueryParam("page") Integer page, @QueryParam("pageSize") Integer pageSize) {
        return paginada(reservaDayService.pagina(localDelToken(), usuarioId, null, null, null,
            PeticionPagina.de(page, pageSize)), "Reservas del usuario obtenidas exitosamente");
    }

    /**
     * GET /api/reservations/day/local/{localId} - Obtener reservas de un local
     */
    @GET
    @Path("/local/{localId}")
    @Secure(permissions = {RESERVATIONS_LISTAR})
    public ApiResponse<List<ReservaDayResponseDto>> obtenerReservasLocal(@PathParam("localId") Integer localId,
                                         @QueryParam("page") Integer page, @QueryParam("pageSize") Integer pageSize) {
        if (!principal().puedeAccederA(localId)) {
            throw new ApiException(Response.Status.NOT_FOUND, "NO_ENCONTRADO", "Local no encontrado");
        }
        return paginada(reservaDayService.pagina(localId, null, null, null, null, PeticionPagina.de(page, pageSize)),
            "Reservas del local obtenidas exitosamente");
    }

    /**
     * GET /api/reservations/day/fecha/{fecha} - Obtener reservas por fecha específica
     */
    @GET
    @Path("/fecha/{fecha}")
    @Secure(permissions = {RESERVATIONS_LISTAR})
    public ApiResponse<List<ReservaDayResponseDto>> obtenerReservasPorFecha(@PathParam("fecha") String fecha,
                                            @QueryParam("page") Integer page, @QueryParam("pageSize") Integer pageSize) {
        return paginada(reservaDayService.pagina(localDelToken(), null, fecha(fecha), null, null,
            PeticionPagina.de(page, pageSize)), "Reservas para la fecha obtenidas exitosamente");
    }

    /**
     * POST /api/reservations/day - Reservar un día. Sin usuarioId reserva para uno mismo; sin localId,
     * en el local del token. Errores: DIA_OCUPADO (409), FECHA_INVALIDA (400), RESERVA_NO_PROPIA (403).
     */
    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    @Secure(permissions = {RESERVATIONS_CREAR})
    @ResponseStatus(201)
    public ApiResponse<ReservaDayResponseDto> crearReserva(CreateReservaDayDto dto) {
        JwtPrincipal yo = principal();
        if (dto == null || dto.getFechaReserva() == null) {
            throw new ApiException(Response.Status.BAD_REQUEST, "PETICION_INVALIDA", "fechaReserva es obligatoria");
        }
        Integer localId = dto.getLocalId() != null ? dto.getLocalId() : yo.getLocalId();
        if (localId == null) {
            throw new ApiException(Response.Status.BAD_REQUEST, "PETICION_INVALIDA", "localId es obligatorio");
        }
        if (!yo.puedeAccederA(localId)) {
            throw new ApiException(Response.Status.NOT_FOUND, "NO_ENCONTRADO", "Local no encontrado");
        }
        Integer usuarioId = dto.getUsuarioId() != null ? dto.getUsuarioId() : yo.getUserId();
        if (!usuarioId.equals(yo.getUserId())) {
            exigirGestion();
            if (!reservaDayService.usuarioDelLocal(usuarioId, localId)) {
                throw new ApiException(Response.Status.NOT_FOUND, "NO_ENCONTRADO", "Usuario no encontrado");
            }
        }
        if (dto.getFechaReserva().isBefore(LocalDate.now())) {
            throw new ApiException(Response.Status.BAD_REQUEST, "FECHA_INVALIDA", "No se pueden reservar días pasados");
        }

        // Quien puede aprobar reserva ya aprobado; si no, queda pendiente y se avisa a quien aprueba
        boolean aprueba = yo.tienePermiso(RESERVATIONS_APROBAR);
        ReservaDay reserva = reservaDayService.crearReserva(usuarioId, localId, dto.getFechaReserva(),
            dto.getDescripcion(), aprueba ? yo.getUserId() : null);
        if (!aprueba) {
            avisos.pendiente(reserva);
        }
        return ApiResponse.success(reservaDayService.convertirADto(reserva),
            aprueba ? "Día reservado" : "Día reservado, pendiente de aprobar");
    }

    /**
     * PUT /api/reservations/day/{id} - Cambiar la descripción de una reserva (la fecha no se cambia:
     * se cancela y se reserva otra).
     */
    @PUT
    @Path("/{id}")
    @Consumes(MediaType.APPLICATION_JSON)
    @Secure(permissions = {RESERVATIONS_EDITAR, RESERVATIONS_CREAR})
    public ApiResponse<ReservaDayResponseDto> actualizarReserva(@PathParam("id") Integer id, CreateReservaDayDto dto) {
        ReservaDay reserva = reservaModificable(id);
        reserva = reservaDayService.actualizarDescripcion(reserva.getId(), dto == null ? null : dto.getDescripcion());
        return ApiResponse.success(reservaDayService.convertirADto(reserva), "Reserva actualizada exitosamente");
    }

    /**
     * DELETE /api/reservations/day/{id} - Cancelar una reserva propia (o cualquiera con reservations.editar).
     * Los días pasados no se cancelan: RESERVA_PASADA (409).
     */
    @DELETE
    @Path("/{id}")
    @Secure(permissions = {RESERVATIONS_CANCELAR})
    public void cancelarReserva(@PathParam("id") Integer id, @QueryParam("motivo") String motivo) {
        ReservaDay reserva = reservaModificable(id);
        reservaDayService.cancelarReserva(reserva.getId(), motivo != null && !motivo.isBlank() ? motivo : "Sin especificar");
    }

    /** GET /api/reservations/day/pendientes - Reservas por aprobar del local, de hoy en adelante. */
    @GET
    @Path("/pendientes")
    @Secure(permissions = {RESERVATIONS_APROBAR})
    public ApiResponse<List<ReservaDayResponseDto>> pendientes() {
        Integer local = principal().getLocalId();
        List<ReservaDay> reservas = local == null ? List.of() : reservaDayService.pendientes(local);
        Map<Integer, String> nombres = reservaDayService.nombres(
            reservas.stream().map(ReservaDay::getUsuarioId).distinct().toList());
        return ApiResponse.success(reservas.stream()
            .map(r -> reservaDayService.convertirADto(r, nombres.get(r.getUsuarioId()))).toList(), "Reservas por aprobar");
    }

    /** POST /api/reservations/day/{id}/aprobar - Aprueba una reserva pendiente y avisa al socio. */
    @POST
    @Path("/{id}/aprobar")
    @Secure(permissions = {RESERVATIONS_APROBAR})
    public ApiResponse<ReservaDayResponseDto> aprobar(@PathParam("id") Integer id) {
        reservaAccesible(id);
        ReservaDay reserva = reservaDayService.aprobar(id, principal().getUserId());
        avisos.aprobada(reserva);
        return ApiResponse.success(reservaDayService.convertirADto(reserva), "Reserva aprobada");
    }

    /** POST /api/reservations/day/{id}/rechazar - Rechaza una reserva pendiente (motivo obligatorio) y libera el día. */
    @POST
    @Path("/{id}/rechazar")
    @Consumes(MediaType.APPLICATION_JSON)
    @Secure(permissions = {RESERVATIONS_APROBAR})
    public ApiResponse<ReservaDayResponseDto> rechazar(@PathParam("id") Integer id, Map<String, String> cuerpo) {
        String motivo = cuerpo == null ? null : cuerpo.get("motivo");
        if (motivo == null || motivo.isBlank()) {
            throw new ApiException(Response.Status.BAD_REQUEST, "CAMPO_REQUERIDO", "Indica el motivo");
        }
        reservaAccesible(id);
        ReservaDay reserva = reservaDayService.rechazar(id, principal().getUserId(), motivo.trim());
        avisos.rechazada(reserva);
        return ApiResponse.success(reservaDayService.convertirADto(reserva), "Reserva rechazada");
    }

    /**
     * POST /api/reservations/day/recordatorio-limpieza - Envía ya el email de dejar el local limpio a quien lo tuvo
     * reservado en los últimos 7 días y aún no lo recibió. Lo mismo hace cada día el servidor según la norma del local.
     */
    @POST
    @Path("/recordatorio-limpieza")
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {RESERVATIONS_EDITAR})
    public ApiResponse<ResultadoEnvio> enviarRecordatorioLimpieza(@QueryParam("localId") Integer localId) {
        JwtPrincipal p = principal();
        Integer local = Boolean.TRUE.equals(p.isGod()) ? localId : p.getLocalId();
        if (local == null) {
            throw new ApiException(Response.Status.BAD_REQUEST, "LOCAL_REQUERIDO", "Indica localId");
        }
        ResultadoEnvio r = recordatorios.enviarAhora(local, LocalDate.now());
        if (r.enviados() == 0 && r.fallidos() > 0) {
            throw new ApiException(Response.Status.SERVICE_UNAVAILABLE, "EMAIL_NO_ENVIADO",
                "No se ha podido enviar ningún email. Inténtalo más tarde.");
        }
        return ApiResponse.success(r, r.enviados() == 0 ? "No había nadie a quien avisar" : "Recordatorios enviados");
    }

    private JwtPrincipal principal() {
        return (JwtPrincipal) securityContext.getUserPrincipal();
    }

    /** Local al que se limita el listado: el del token, o ninguno (null) para el god. */
    private Integer localDelToken() {
        JwtPrincipal p = principal();
        return Boolean.TRUE.equals(p.isGod()) ? null : p.getLocalId();
    }

    private ApiResponse<List<ReservaDayResponseDto>> paginada(Pagina<ReservaDay> pagina, String mensaje) {
        Map<Integer, String> nombres = reservaDayService.nombres(
            pagina.items().stream().map(ReservaDay::getUsuarioId).distinct().toList());
        return ApiResponse.paginada(pagina.map(r -> reservaDayService.convertirADto(r, nombres.get(r.getUsuarioId()))),
            mensaje);
    }

    private ReservaDay reservaAccesible(Integer id) {
        return reservaDayService.obtenerPorId(id)
            .filter(r -> principal().puedeAccederA(r.getLocalId()))
            .orElseThrow(() -> new ApiException(Response.Status.NOT_FOUND, "NO_ENCONTRADO", "Reserva no encontrada"));
    }

    /** Reserva activa, propia (o con permiso de gestión) y de hoy en adelante. */
    private ReservaDay reservaModificable(Integer id) {
        ReservaDay reserva = reservaAccesible(id);
        if (Boolean.TRUE.equals(reserva.getCancelada())) {
            throw new ApiException(Response.Status.NOT_FOUND, "NO_ENCONTRADO", "Reserva no encontrada");
        }
        if (!reserva.getUsuarioId().equals(principal().getUserId())) {
            exigirGestion();
        }
        if (reserva.getFechaReserva().isBefore(LocalDate.now())) {
            throw new ApiException(Response.Status.CONFLICT, "RESERVA_PASADA", "Ese día ya ha pasado");
        }
        return reserva;
    }

    private void exigirGestion() {
        if (!principal().tienePermiso(RESERVATIONS_EDITAR)) {
            throw new ApiException(Response.Status.FORBIDDEN, "RESERVA_NO_PROPIA", "Solo puedes gestionar tus reservas");
        }
    }

    private static LocalDate fecha(String texto) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(texto);
        } catch (DateTimeParseException e) {
            throw new ApiException(Response.Status.BAD_REQUEST, "FECHA_INVALIDA", "Formato de fecha inválido. Usa YYYY-MM-DD");
        }
    }
}
