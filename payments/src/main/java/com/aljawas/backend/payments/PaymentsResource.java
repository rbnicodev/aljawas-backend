package com.aljawas.backend.payments;

import com.aljawas.backend.payments.service.PagoService;
import com.aljawas.backend.payments.dto.PagoResponseDto;
import com.aljawas.backend.payments.dto.CreatePagoDto;
import com.aljawas.backend.payments.model.Pago;
import com.aljawas.backend.users.dto.ApiResponse;
import com.aljawas.backend.auth.annotation.Secure;
import static com.aljawas.backend.auth.annotation.Permisos.*;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.SecurityContext;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.stream.Collectors;

@Path("/api/payments")
public class PaymentsResource {
    
    @Inject
    private PagoService pagoService;
    
    @Context
    private SecurityContext securityContext;
    
    /**
     * GET /api/payments - Listar todos los pagos
     */
    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {PAYMENTS_LISTAR})
    public Response listarPagos() {
        try {
            List<Pago> pagos = pagoService.obtenerTodos();
            List<PagoResponseDto> dtos = pagos.stream()
                .map(pagoService::convertirADto)
                .collect(Collectors.toList());
            
            return Response.ok(ApiResponse.success(dtos, "Pagos obtenidos exitosamente")).build();
        } catch (Exception e) {
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                .entity(ApiResponse.error("INTERNAL_ERROR", "Error al obtener pagos: " + e.getMessage()))
                .build();
        }
    }
    
    /**
     * GET /api/payments/{id} - Obtener un pago específico
     */
    @GET
    @Path("/{id}")
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {PAYMENTS_LISTAR})
    public Response obtenerPago(@PathParam("id") Integer id) {
        try {
            Pago pago = pagoService.obtenerPorId(id).orElse(null);
            if (pago == null) {
                return Response.status(Response.Status.NOT_FOUND)
                    .entity(ApiResponse.error("NOT_FOUND", "Pago no encontrado"))
                    .build();
            }
            
            PagoResponseDto dto = pagoService.convertirADto(pago);
            return Response.ok(ApiResponse.success(dto, "Pago obtenido exitosamente")).build();
        } catch (Exception e) {
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                .entity(ApiResponse.error("INTERNAL_ERROR", "Error al obtener pago: " + e.getMessage()))
                .build();
        }
    }
    
    /**
     * GET /api/payments/usuario/{usuarioId} - Obtener historial de pagos de un usuario
     */
    @GET
    @Path("/usuario/{usuarioId}")
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {PAYMENTS_LISTAR})
    public Response obtenerPagosUsuario(@PathParam("usuarioId") Integer usuarioId) {
        try {
            List<Pago> pagos = pagoService.obtenerPorUsuario(usuarioId);
            List<PagoResponseDto> dtos = pagos.stream()
                .map(pagoService::convertirADto)
                .collect(Collectors.toList());
            
            return Response.ok(ApiResponse.success(dtos, "Pagos del usuario obtenidos exitosamente")).build();
        } catch (Exception e) {
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                .entity(ApiResponse.error("INTERNAL_ERROR", "Error al obtener pagos: " + e.getMessage()))
                .build();
        }
    }
    
    /**
     * GET /api/payments/usuario/{usuarioId}/saldo - Obtener saldo total del usuario
     */
    @GET
    @Path("/usuario/{usuarioId}/saldo")
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {PAYMENTS_LISTAR})
    public Response obtenerSaldoUsuario(@PathParam("usuarioId") Integer usuarioId) {
        try {
            BigDecimal saldo = pagoService.obtenerSaldoUsuario(usuarioId);
            
            var balanceData = new Object() {
                public Integer userId = usuarioId;
                public BigDecimal balance = saldo;
                public String currency = "EUR";
                public LocalDateTime lastUpdated = LocalDateTime.now();
            };
            
            return Response.ok(ApiResponse.success(balanceData, "Saldo obtenido exitosamente")).build();
        } catch (Exception e) {
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                .entity(ApiResponse.error("INTERNAL_ERROR", "Error al obtener saldo: " + e.getMessage()))
                .build();
        }
    }
    
    /**
     * GET /api/payments/local/{localId} - Obtener pagos de un local
     */
    @GET
    @Path("/local/{localId}")
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {PAYMENTS_LISTAR})
    public Response obtenerPagosLocal(@PathParam("localId") Integer localId) {
        try {
            List<Pago> pagos = pagoService.obtenerPorLocal(localId);
            List<PagoResponseDto> dtos = pagos.stream()
                .map(pagoService::convertirADto)
                .collect(Collectors.toList());
            
            return Response.ok(ApiResponse.success(dtos, "Pagos del local obtenidos exitosamente")).build();
        } catch (Exception e) {
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                .entity(ApiResponse.error("INTERNAL_ERROR", "Error al obtener pagos: " + e.getMessage()))
                .build();
        }
    }
    
    /**
     * POST /api/payments - Crear un nuevo pago
     */
    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {PAYMENTS_PROCESAR})
    public Response crearPago(CreatePagoDto dto) {
        try {
            if (dto.getUsuarioId() == null || dto.getLocalId() == null || dto.getMonto() == null) {
                return Response.status(Response.Status.BAD_REQUEST)
                    .entity(ApiResponse.error("INVALID_REQUEST", "usuarioId, localId y monto son obligatorios"))
                    .build();
            }
            
            if (dto.getMonto().signum() <= 0) {
                return Response.status(Response.Status.BAD_REQUEST)
                    .entity(ApiResponse.error("INVALID_AMOUNT", "El monto debe ser mayor a 0"))
                    .build();
            }
            
            Pago pago = pagoService.crearPago(
                dto.getUsuarioId(),
                dto.getLocalId(),
                dto.getMonto(),
                dto.getDescripcion(),
                dto.getMetodoPago(),
                dto.getReferencia()
            );
            
            PagoResponseDto responseDto = pagoService.convertirADto(pago);
            return Response.status(Response.Status.CREATED)
                .entity(ApiResponse.success(responseDto, "Pago registrado exitosamente"))
                .build();
        } catch (Exception e) {
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                .entity(ApiResponse.error("INTERNAL_ERROR", "Error al crear pago: " + e.getMessage()))
                .build();
        }
    }
    
    @GET
    @Path("/health")
    @Produces(MediaType.APPLICATION_JSON)
    public String health() {
        return "{\"status\":\"healthy\"}";
    }
}
