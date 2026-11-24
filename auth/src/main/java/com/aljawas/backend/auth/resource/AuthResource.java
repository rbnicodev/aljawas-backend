package com.aljawas.backend.auth.resource;

import com.aljawas.backend.auth.dto.LoginResponse;
import com.aljawas.backend.auth.dto.OAuthCallbackRequest;
import com.aljawas.backend.auth.dto.RefreshTokenRequest;
import com.aljawas.backend.auth.service.JwtService;
import com.aljawas.backend.auth.service.OAuthService;
import com.aljawas.backend.auth.service.RolesUsuarioService;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import com.aljawas.backend.auth.annotation.Secure;
import static com.aljawas.backend.auth.annotation.Roles.*;

import java.util.UUID;
import java.time.LocalDateTime;

@Path("/api/auth")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class AuthResource {
    
    @Inject
    JwtService jwtService;
    
    @Inject
    OAuthService oauthService;

    @Inject
    RolesUsuarioService rolesUsuarioService;
    
    /**
     * GET /api/auth/oauth/google/login
     * Retorna la URL de login de Google para redirigir al usuario
     */
    @GET
    @Path("/oauth/google/login")
    public Response loginGoogle() {
        String state = UUID.randomUUID().toString();
        String loginUrl = oauthService.generarUrlLoginGoogle(state);
        
        return Response.ok(new LoginUrlResponse(loginUrl, state)).build();
    }
    
    /**
     * GET /api/auth/oauth/facebook/login
     */
    @GET
    @Path("/oauth/facebook/login")
    public Response loginFacebook() {
        String state = UUID.randomUUID().toString();
        String loginUrl = oauthService.generarUrlLoginFacebook(state);
        
        return Response.ok(new LoginUrlResponse(loginUrl, state)).build();
    }
    
    /**
     * GET /api/auth/oauth/apple/login
     */
    @GET
    @Path("/oauth/apple/login")
    public Response loginApple() {
        String state = UUID.randomUUID().toString();
        String loginUrl = oauthService.generarUrlLoginApple(state);
        
        return Response.ok(new LoginUrlResponse(loginUrl, state)).build();
    }
    
    /**
     * POST /api/auth/oauth/google/callback
     * El frontend envía el code del callback de Google
     */
    @POST
    @Path("/oauth/google/callback")
    public Response callbackGoogle(OAuthCallbackRequest request,
                                   @Context HttpHeaders headers) {
        try {
            String userAgent = headers.getHeaderString("User-Agent");
            String ipAddress = headers.getHeaderString("X-Forwarded-For");
            if (ipAddress == null) {
                ipAddress = headers.getHeaderString("X-Real-IP");
            }
            if (ipAddress == null) {
                ipAddress = "unknown";
            }
            
            LoginResponse response = oauthService.procesarCallbackGoogle(
                request.code,
                request.dispositivoId,
                userAgent,
                ipAddress
            );
            
            return Response.ok(response).build();
        } catch (Exception e) {
            return Response.status(Response.Status.UNAUTHORIZED)
                    .entity(new ErrorResponse("Autenticación fallida: " + e.getMessage()))
                    .build();
        }
    }
    
    /**
     * POST /api/auth/oauth/facebook/callback
     */
    @POST
    @Path("/oauth/facebook/callback")
    public Response callbackFacebook(OAuthCallbackRequest request,
                                     @Context HttpHeaders headers) {
        try {
            String userAgent = headers.getHeaderString("User-Agent");
            String ipAddress = headers.getHeaderString("X-Forwarded-For");
            if (ipAddress == null) {
                ipAddress = headers.getHeaderString("X-Real-IP");
            }
            if (ipAddress == null) {
                ipAddress = "unknown";
            }
            
            LoginResponse response = oauthService.procesarCallbackFacebook(
                request.code,
                request.dispositivoId,
                userAgent,
                ipAddress
            );
            
            return Response.ok(response).build();
        } catch (Exception e) {
            return Response.status(Response.Status.UNAUTHORIZED)
                    .entity(new ErrorResponse("Autenticación fallida: " + e.getMessage()))
                    .build();
        }
    }
    
    /**
     * POST /api/auth/oauth/apple/callback
     */
    @POST
    @Path("/oauth/apple/callback")
    public Response callbackApple(OAuthCallbackRequest request,
                                  @Context HttpHeaders headers) {
        try {
            String userAgent = headers.getHeaderString("User-Agent");
            String ipAddress = headers.getHeaderString("X-Forwarded-For");
            if (ipAddress == null) {
                ipAddress = headers.getHeaderString("X-Real-IP");
            }
            if (ipAddress == null) {
                ipAddress = "unknown";
            }
            
            LoginResponse response = oauthService.procesarCallbackApple(
                request.code,
                request.dispositivoId,
                userAgent,
                ipAddress
            );
            
            return Response.ok(response).build();
        } catch (Exception e) {
            return Response.status(Response.Status.UNAUTHORIZED)
                    .entity(new ErrorResponse("Autenticación fallida: " + e.getMessage()))
                    .build();
        }
    }
    
    /**
     * POST /api/auth/refresh
     * Refresca el JWT usando un refresh token
     */
    @POST
    @Path("/refresh")
    public Response refresh(RefreshTokenRequest request,
                            @Context HttpHeaders headers) {
        try {
            if (request.refreshToken == null || request.dispositivoId == null) {
                return Response.status(Response.Status.BAD_REQUEST)
                        .entity(new ErrorResponse("refresh_token y dispositivo_id requeridos"))
                        .build();
            }
            
            // Aquí necesitaríamos validar el refresh token y obtener datos del usuario
            // Por ahora, esto es un placeholder
            throw new UnsupportedOperationException("Implementación pendiente: Validar refresh token");
            
        } catch (Exception e) {
            return Response.status(Response.Status.UNAUTHORIZED)
                    .entity(new ErrorResponse("Refresh fallido: " + e.getMessage()))
                    .build();
        }
    }
    
    /**
     * POST /api/auth/logout
     * Revoca los tokens del usuario
     */
    @POST
    @Path("/logout")
    @Consumes(MediaType.APPLICATION_JSON)
    @Secure(roles = {USUARIO, TESORERO, NOTICIAS, MENUS, ADMINISTRADOR})
    public Response logout(@HeaderParam("Authorization") String authHeader) {
        try {
            if (authHeader == null || !authHeader.startsWith("Bearer ")) {
                return Response.status(Response.Status.UNAUTHORIZED)
                        .entity(new ErrorResponse("Authorization header inválido"))
                        .build();
            }
            
            // Aquí necesitaríamos extraer el usuario del JWT y revocar sus tokens
            // Por ahora, esto es un placeholder
            throw new UnsupportedOperationException("Implementación pendiente: Logout");
            
        } catch (Exception e) {
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                    .entity(new ErrorResponse("Logout fallido: " + e.getMessage()))
                    .build();
        }
    }

    /**
     * GET /api/auth/test-token
     * SOLO PARA DESARROLLO: Genera un JWT de prueba
     * No requiere autenticación
     */
    @GET
    @Path("/test-token")
    public Response generateTestToken(
            @QueryParam("usuario_id") @DefaultValue("1") Integer usuarioId,
            @QueryParam("email") @DefaultValue("admin@aljawas.local") String email,
            @QueryParam("local_id") @DefaultValue("1") Integer localId,
            @QueryParam("es_god") @DefaultValue("true") Boolean esGod) {
        try {
            String jwt = jwtService.generarJwt(
                usuarioId,
                email,
                localId,
                esGod,
                rolesUsuarioService.rolesDe(usuarioId),
                "swagger-test-device"
            );
            
            return Response.ok(new TestTokenResponse(jwt)).build();
        } catch (Exception e) {
            java.util.logging.Logger.getLogger("AuthResource").log(java.util.logging.Level.SEVERE, "Error generando token", e);
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                    .entity(new ErrorResponse("Error generando token: " + e.getMessage() + " | Causa: " + (e.getCause() != null ? e.getCause().getMessage() : "desconocida")))
                    .build();
        }
    }
    
    // Helper DTOs
    
    static class LoginUrlResponse {
        public String login_url;
        public String state;
        
        public LoginUrlResponse(String loginUrl, String state) {
            this.login_url = loginUrl;
            this.state = state;
        }
    }

    static class TestTokenResponse {
        public String token;
        public String type = "Bearer";
        public long expires_in = 3600; // 1 hora en segundos
        public String instructions;

        public TestTokenResponse(String token) {
            this.token = token;
            this.instructions = "Copy this token and use it in Swagger: click 'Authorize' and paste: Bearer " + token;
        }
    }
    
    static class ErrorResponse {
        public String error;
        public String timestamp;
        
        public ErrorResponse(String error) {
            this.error = error;
            this.timestamp = LocalDateTime.now().toString();
        }
    }
}
