package com.aljawas.backend.reservations;

import com.aljawas.backend.reservations.service.ReservaDayService;
import com.aljawas.backend.reservations.dto.ReservaDayResponseDto;
import com.aljawas.backend.reservations.dto.CreateReservaDayDto;
import com.aljawas.backend.reservations.model.ReservaDay;
import com.aljawas.backend.users.dto.ApiResponse;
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
    public Response listarReservas() {
        try {
            JwtPrincipal p = principal();
            List<ReservaDay> reservas = Boolean.TRUE.equals(p.isGod())
                ? reservaDayService.obtenerTodas()
                : reservaDayService.obtenerPorLocal(p.getLocalId());
            List<ReservaDayResponseDto> dtos = reservas.stream()
                .map(reservaDayService::convertirADto)
                .collect(Collectors.toList());
            
            return Response.ok(ApiResponse.success(dtos, "Reservas obtenidas exitosamente")).build();
        } catch (Exception e) {
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                .entity(ApiResponse.error("INTERNAL_ERROR", "Error al obtener reservas: " + e.getMessage()))
                .build();
        }
    }
    
    /**
     * GET /api/reservations/day/{id} - Obtener una reserva específica
     */
    @GET
    @Path("/{id}")
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {RESERVATIONS_LISTAR})
    public Response obtenerReserva(@PathParam("id") Integer id) {
        try {
            ReservaDay reserva = reservaDayService.obtenerPorId(id).orElse(null);
            if (reserva == null || !principal().puedeAccederA(reserva.getLocalId())) {
                return Response.status(Response.Status.NOT_FOUND)
                    .entity(ApiResponse.error("NOT_FOUND", "Reserva no encontrada"))
                    .build();
            }
            
            ReservaDayResponseDto dto = reservaDayService.convertirADto(reserva);
            return Response.ok(ApiResponse.success(dto, "Reserva obtenida exitosamente")).build();
        } catch (Exception e) {
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                .entity(ApiResponse.error("INTERNAL_ERROR", "Error al obtener reserva: " + e.getMessage()))
                .build();
        }
    }
    
    /**
     * GET /api/reservations/day/usuario/{usuarioId} - Obtener reservas de un usuario
     */
    @GET
    @Path("/usuario/{usuarioId}")
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {RESERVATIONS_LISTAR})
    public Response obtenerReservasUsuario(@PathParam("usuarioId") Integer usuarioId) {
        try {
            List<ReservaDay> reservas = delLocalDelToken(reservaDayService.obtenerPorUsuario(usuarioId));
            List<ReservaDayResponseDto> dtos = reservas.stream()
                .map(reservaDayService::convertirADto)
                .collect(Collectors.toList());
            
            return Response.ok(ApiResponse.success(dtos, "Reservas del usuario obtenidas exitosamente")).build();
        } catch (Exception e) {
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                .entity(ApiResponse.error("INTERNAL_ERROR", "Error al obtener reservas: " + e.getMessage()))
                .build();
        }
    }
    
    /**
     * GET /api/reservations/day/local/{localId} - Obtener reservas de un local
     */
    @GET
    @Path("/local/{localId}")
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {RESERVATIONS_LISTAR})
    public Response obtenerReservasLocal(@PathParam("localId") Integer localId) {
        try {
            if (!principal().puedeAccederA(localId)) {
                return Response.status(Response.Status.NOT_FOUND)
                    .entity(ApiResponse.error("NOT_FOUND", "Local no encontrado"))
                    .build();
            }
            List<ReservaDay> reservas = reservaDayService.obtenerPorLocal(localId);
            List<ReservaDayResponseDto> dtos = reservas.stream()
                .map(reservaDayService::convertirADto)
                .collect(Collectors.toList());
            
            return Response.ok(ApiResponse.success(dtos, "Reservas del local obtenidas exitosamente")).build();
        } catch (Exception e) {
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                .entity(ApiResponse.error("INTERNAL_ERROR", "Error al obtener reservas: " + e.getMessage()))
                .build();
        }
    }
    
    /**
     * GET /api/reservations/day/fecha/{fecha} - Obtener reservas por fecha específica
     */
    @GET
    @Path("/fecha/{fecha}")
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {RESERVATIONS_LISTAR})
    public Response obtenerReservasPorFecha(@PathParam("fecha") String fecha) {
        try {
            LocalDate fechaReserva = LocalDate.parse(fecha);
            List<ReservaDay> reservas = delLocalDelToken(reservaDayService.obtenerPorFecha(fechaReserva));
            List<ReservaDayResponseDto> dtos = reservas.stream()
                .map(reservaDayService::convertirADto)
                .collect(Collectors.toList());
            
            return Response.ok(ApiResponse.success(dtos, "Reservas para la fecha obtenidas exitosamente")).build();
        } catch (Exception e) {
            return Response.status(Response.Status.BAD_REQUEST)
                .entity(ApiResponse.error("INVALID_DATE", "Formato de fecha inválido. Usa YYYY-MM-DD"))
                .build();
        }
    }
    
    /**
     * POST /api/reservations/day - Crear una nueva reserva de día
     */
    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {RESERVATIONS_CREAR})
    public Response crearReserva(CreateReservaDayDto dto) {
        try {
            if (dto.getUsuarioId() == null || dto.getLocalId() == null || dto.getFechaReserva() == null) {
                return Response.status(Response.Status.BAD_REQUEST)
                    .entity(ApiResponse.error("INVALID_REQUEST", "usuarioId, localId y fechaReserva son obligatorios"))
                    .build();
            }
            
            if (!principal().puedeAccederA(dto.getLocalId())) {
                return Response.status(Response.Status.NOT_FOUND)
                    .entity(ApiResponse.error("NOT_FOUND", "Local no encontrado"))
                    .build();
            }

            if (dto.getFechaReserva().isBefore(LocalDate.now())) {
                return Response.status(Response.Status.BAD_REQUEST)
                    .entity(ApiResponse.error("INVALID_DATE", "No se pueden crear reservas para fechas pasadas"))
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
        } catch (Exception e) {
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                .entity(ApiResponse.error("INTERNAL_ERROR", "Error al crear reserva: " + e.getMessage()))
                .build();
        }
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
        try {
            if (!reservaDeLocalDelToken(id)) {
                return Response.status(Response.Status.NOT_FOUND)
                    .entity(ApiResponse.error("NOT_FOUND", "Reserva no encontrada"))
                    .build();
            }
            ReservaDay reserva = reservaDayService.actualizarReserva(
                id, 
                dto.getDescripcion(), 
                null
            );
            
            if (reserva == null) {
                return Response.status(Response.Status.NOT_FOUND)
                    .entity(ApiResponse.error("NOT_FOUND", "Reserva no encontrada"))
                    .build();
            }
            
            ReservaDayResponseDto responseDto = reservaDayService.convertirADto(reserva);
            return Response.ok(ApiResponse.success(responseDto, "Reserva actualizada exitosamente")).build();
        } catch (Exception e) {
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                .entity(ApiResponse.error("INTERNAL_ERROR", "Error al actualizar reserva: " + e.getMessage()))
                .build();
        }
    }
    
    /**
     * DELETE /api/reservations/day/{id} - Cancelar una reserva
     */
    @DELETE
    @Path("/{id}")
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {RESERVATIONS_CANCELAR})
    public Response cancelarReserva(@PathParam("id") Integer id, @QueryParam("motivo") String motivo) {
        try {
            boolean cancelada = reservaDeLocalDelToken(id)
                && reservaDayService.cancelarReserva(id, motivo != null ? motivo : "Sin especificar");
            
            if (!cancelada) {
                return Response.status(Response.Status.NOT_FOUND)
                    .entity(ApiResponse.error("NOT_FOUND", "Reserva no encontrada"))
                    .build();
            }
            
            return Response.ok(ApiResponse.success(null, "Reserva cancelada exitosamente")).build();
        } catch (Exception e) {
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                .entity(ApiResponse.error("INTERNAL_ERROR", "Error al cancelar reserva: " + e.getMessage()))
                .build();
        }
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

    private List<ReservaDay> delLocalDelToken(List<ReservaDay> reservas) {
        JwtPrincipal p = principal();
        return reservas.stream()
            .filter(r -> p.puedeAccederA(r.getLocalId()))
            .collect(Collectors.toList());
    }

    private boolean reservaDeLocalDelToken(Integer id) {
        return reservaDayService.obtenerPorId(id)
            .map(r -> principal().puedeAccederA(r.getLocalId()))
            .orElse(false);
    }
}
