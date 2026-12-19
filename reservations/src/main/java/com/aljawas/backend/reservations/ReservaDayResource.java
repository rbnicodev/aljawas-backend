package com.aljawas.backend.reservations;

import com.aljawas.backend.reservations.service.ReservaDayService;
import com.aljawas.backend.reservations.dto.ReservaDayResponseDto;
import com.aljawas.backend.reservations.dto.CreateReservaDayDto;
import com.aljawas.backend.reservations.model.ReservaDay;
import com.aljawas.backend.shared.ApiResponse;
import com.aljawas.backend.shared.paginacion.Pagina;
import com.aljawas.backend.shared.paginacion.PeticionPagina;
import com.aljawas.backend.auth.annotation.Secure;
import com.aljawas.backend.auth.filter.JwtSecurityContext.JwtPrincipal;
import static com.aljawas.backend.auth.annotation.Permisos.*;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.SecurityContext;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.stream.Collectors;

@Path("/api/reservations/day")
public class ReservaDayResource {
    
    @Inject
    private ReservaDayService reservaDayService;
    
    @Context
    private SecurityContext securityContext;
    
    /**
     * GET /api/reservations/day - Listar todas las reservas de día
     */
    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {RESERVATIONS_LISTAR})
    public Response listarReservas(@QueryParam("page") Integer page, @QueryParam("pageSize") Integer pageSize) {
        return paginada(reservaDayService.pagina(localDelToken(), null, null, PeticionPagina.de(page, pageSize)),
            "Reservas obtenidas exitosamente");
    }
    
    /**
     * GET /api/reservations/day/{id} - Obtener una reserva específica
     */
    @GET
    @Path("/{id}")
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {RESERVATIONS_LISTAR})
    public Response obtenerReserva(@PathParam("id") Integer id) {
        ReservaDay reserva = reservaDayService.obtenerPorId(id).orElse(null);
        if (reserva == null || !principal().puedeAccederA(reserva.getLocalId())) {
            return Response.status(Response.Status.NOT_FOUND)
                .entity(ApiResponse.error("NO_ENCONTRADO", "Reserva no encontrada"))
                .build();
        }
        
        ReservaDayResponseDto dto = reservaDayService.convertirADto(reserva);
        return Response.ok(ApiResponse.success(dto, "Reserva obtenida exitosamente")).build();
    }
    
    /**
     * GET /api/reservations/day/usuario/{usuarioId} - Obtener reservas de un usuario
     */
    @GET
    @Path("/usuario/{usuarioId}")
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {RESERVATIONS_LISTAR})
    public Response obtenerReservasUsuario(@PathParam("usuarioId") Integer usuarioId,
                                           @QueryParam("page") Integer page, @QueryParam("pageSize") Integer pageSize) {
        return paginada(reservaDayService.pagina(localDelToken(), usuarioId, null, PeticionPagina.de(page, pageSize)),
            "Reservas del usuario obtenidas exitosamente");
    }
    
    /**
     * GET /api/reservations/day/local/{localId} - Obtener reservas de un local
     */
    @GET
    @Path("/local/{localId}")
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {RESERVATIONS_LISTAR})
    public Response obtenerReservasLocal(@PathParam("localId") Integer localId,
                                         @QueryParam("page") Integer page, @QueryParam("pageSize") Integer pageSize) {
        if (!principal().puedeAccederA(localId)) {
            return Response.status(Response.Status.NOT_FOUND)
                .entity(ApiResponse.error("NO_ENCONTRADO", "Local no encontrado"))
                .build();
        }
        return paginada(reservaDayService.pagina(localId, null, null, PeticionPagina.de(page, pageSize)),
            "Reservas del local obtenidas exitosamente");
    }
    
    /**
     * GET /api/reservations/day/fecha/{fecha} - Obtener reservas por fecha específica
     */
    @GET
    @Path("/fecha/{fecha}")
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {RESERVATIONS_LISTAR})
    public Response obtenerReservasPorFecha(@PathParam("fecha") String fecha,
                                            @QueryParam("page") Integer page, @QueryParam("pageSize") Integer pageSize) {
        LocalDate fechaReserva;
        try {
            fechaReserva = LocalDate.parse(fecha);
        } catch (DateTimeParseException e) {
            return Response.status(Response.Status.BAD_REQUEST)
                .entity(ApiResponse.error("FECHA_INVALIDA", "Formato de fecha inválido. Usa YYYY-MM-DD"))
                .build();
        }
        return paginada(reservaDayService.pagina(localDelToken(), null, fechaReserva, PeticionPagina.de(page, pageSize)),
            "Reservas para la fecha obtenidas exitosamente");
    }
    
    /**
     * POST /api/reservations/day - Crear una nueva reserva de día
     */
    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {RESERVATIONS_CREAR})
    public Response crearReserva(CreateReservaDayDto dto) {
        if (dto.getUsuarioId() == null || dto.getLocalId() == null || dto.getFechaReserva() == null) {
            return Response.status(Response.Status.BAD_REQUEST)
                .entity(ApiResponse.error("PETICION_INVALIDA", "usuarioId, localId y fechaReserva son obligatorios"))
                .build();
        }
        
        if (!principal().puedeAccederA(dto.getLocalId())) {
            return Response.status(Response.Status.NOT_FOUND)
                .entity(ApiResponse.error("NO_ENCONTRADO", "Local no encontrado"))
                .build();
        }

        if (dto.getFechaReserva().isBefore(LocalDate.now())) {
            return Response.status(Response.Status.BAD_REQUEST)
                .entity(ApiResponse.error("FECHA_INVALIDA", "No se pueden crear reservas para fechas pasadas"))
                .build();
        }
        
        ReservaDay reserva = reservaDayService.crearReserva(
            dto.getUsuarioId(), 
            dto.getLocalId(), 
            dto.getFechaReserva(),
            dto.getDescripcion()
        );
        
        ReservaDayResponseDto responseDto = reservaDayService.convertirADto(reserva);
        return Response.status(Response.Status.CREATED)
            .entity(ApiResponse.success(responseDto, "Reserva creada exitosamente"))
            .build();
    }
    
    /**
     * PUT /api/reservations/day/{id} - Actualizar una reserva
     */
    @PUT
    @Path("/{id}")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {RESERVATIONS_EDITAR})
    public Response actualizarReserva(@PathParam("id") Integer id, CreateReservaDayDto dto) {
        if (!reservaDeLocalDelToken(id)) {
            return Response.status(Response.Status.NOT_FOUND)
                .entity(ApiResponse.error("NO_ENCONTRADO", "Reserva no encontrada"))
                .build();
        }
        ReservaDay reserva = reservaDayService.actualizarReserva(
            id, 
            dto.getDescripcion(), 
            null
        );
        
        if (reserva == null) {
            return Response.status(Response.Status.NOT_FOUND)
                .entity(ApiResponse.error("NO_ENCONTRADO", "Reserva no encontrada"))
                .build();
        }
        
        ReservaDayResponseDto responseDto = reservaDayService.convertirADto(reserva);
        return Response.ok(ApiResponse.success(responseDto, "Reserva actualizada exitosamente")).build();
    }
    
    /**
     * DELETE /api/reservations/day/{id} - Cancelar una reserva
     */
    @DELETE
    @Path("/{id}")
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {RESERVATIONS_CANCELAR})
    public Response cancelarReserva(@PathParam("id") Integer id, @QueryParam("motivo") String motivo) {
        boolean cancelada = reservaDeLocalDelToken(id)
            && reservaDayService.cancelarReserva(id, motivo != null ? motivo : "Sin especificar");
        
        if (!cancelada) {
            return Response.status(Response.Status.NOT_FOUND)
                .entity(ApiResponse.error("NO_ENCONTRADO", "Reserva no encontrada"))
                .build();
        }
        
        return Response.ok(ApiResponse.success(null, "Reserva cancelada exitosamente")).build();
    }
    
    @GET
    @Path("/health")
    @Produces(MediaType.APPLICATION_JSON)
    public String health() {
        return "{\"status\":\"healthy\"}";
    }

    private JwtPrincipal principal() {
        return (JwtPrincipal) securityContext.getUserPrincipal();
    }

    /** Local al que se limita el listado: el del token, o ninguno (null) para el god. */
    private Integer localDelToken() {
        JwtPrincipal p = principal();
        return Boolean.TRUE.equals(p.isGod()) ? null : p.getLocalId();
    }

    private Response paginada(Pagina<ReservaDay> pagina, String mensaje) {
        return Response.ok(ApiResponse.paginada(pagina.map(reservaDayService::convertirADto), mensaje)).build();
    }

    private boolean reservaDeLocalDelToken(Integer id) {
        return reservaDayService.obtenerPorId(id)
            .map(r -> principal().puedeAccederA(r.getLocalId()))
            .orElse(false);
    }
}
