package com.aljawas.backend.users;

import com.aljawas.backend.users.service.UsuarioService;
import com.aljawas.backend.users.dto.UsuarioResponseDto;
import com.aljawas.backend.users.dto.ApiResponse;
import com.aljawas.backend.users.model.Usuario;
import com.aljawas.backend.auth.annotation.Secure;
import static com.aljawas.backend.auth.annotation.Permisos.*;
import com.aljawas.backend.auth.filter.JwtFilter;
import com.aljawas.backend.auth.filter.JwtSecurityContext;
import com.aljawas.backend.auth.dto.JwtPayload;
import jakarta.inject.Inject;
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
     * GET /api/users/{id}/balance - Obtener saldo/balance del usuario (para módulo PAGOS)
     * Requiere autenticación JWT + rol TESORERO, ADMINISTRADOR o GOD
     */
    @GET
    @Path("/{id}/balance")
    @Produces(MediaType.APPLICATION_JSON)
    @Secure(permissions = {PAYMENTS_LISTAR})
    public Response obtenerBalance(@PathParam("id") Integer id) {
        try {
            Usuario usuario = usuarioService.obtenerPorId(id).orElse(null);
            if (usuario == null) {
                return Response.status(Response.Status.NOT_FOUND)
                    .entity(ApiResponse.error("NOT_FOUND", "Usuario no encontrado"))
                    .build();
            }
            
            // TODO: Implementar lógica de balance desde módulo PAGOS
            // Por ahora retornamos un balance de demostración
            BalanceDto balanceDto = new BalanceDto(
                id,
                0.0,  // balance actual
                "EUR",
                java.time.LocalDateTime.now()
            );
            
            return Response.ok(ApiResponse.success(balanceDto, "Balance obtenido exitosamente")).build();
            
        } catch (Exception e) {
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                .entity(ApiResponse.error("INTERNAL_ERROR", "Error al obtener balance: " + e.getMessage()))
                .build();
        }
    }
    
    @GET
    @Path("/health")
    @Produces(MediaType.APPLICATION_JSON)
    public String health() {
        return "{\"status\":\"healthy\"}";
    }
    
    /**
     * DTO simple para balance del usuario
     */
    public static class BalanceDto {
        private Integer userId;
        private Double balance;
        private String currency;
        private java.time.LocalDateTime lastUpdated;
        
        public BalanceDto(Integer userId, Double balance, String currency, java.time.LocalDateTime lastUpdated) {
            this.userId = userId;
            this.balance = balance;
            this.currency = currency;
            this.lastUpdated = lastUpdated;
        }
        
        // Getters
        public Integer getUserId() { return userId; }
        public Double getBalance() { return balance; }
        public String getCurrency() { return currency; }
        public java.time.LocalDateTime getLastUpdated() { return lastUpdated; }
    }
}
