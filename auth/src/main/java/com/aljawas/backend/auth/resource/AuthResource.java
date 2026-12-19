package com.aljawas.backend.auth.resource;

import com.aljawas.backend.auth.dto.CambiarContrasenaRequest;
import com.aljawas.backend.auth.dto.LoginPasswordRequest;
import com.aljawas.backend.auth.dto.LoginResponse;
import com.aljawas.backend.auth.dto.OAuthCallbackRequest;
import com.aljawas.backend.auth.dto.RecuperarContrasenaRequest;
import com.aljawas.backend.auth.dto.RefreshTokenRequest;
import com.aljawas.backend.auth.dto.RestablecerContrasenaRequest;
import com.aljawas.backend.auth.filter.JwtSecurityContext.JwtPrincipal;
import com.aljawas.backend.auth.security.EstadosOAuth;
import com.aljawas.backend.shared.ApiResponse;
import com.aljawas.backend.auth.security.LimitadorPeticiones;
import com.aljawas.backend.auth.service.DatosUsuarioService;
import com.aljawas.backend.auth.service.DatosUsuarioService.DatosUsuario;
import com.aljawas.backend.auth.service.JwtService;
import com.aljawas.backend.auth.service.OAuthService;
import com.aljawas.backend.auth.service.PasswordAuthService;
import com.aljawas.backend.auth.service.PermisosUsuarioService;
import com.aljawas.backend.auth.service.TokenContrasenaService;
import com.aljawas.backend.mail.EmailException;
import com.aljawas.backend.shared.security.PasswordHasher;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.vertx.core.http.HttpServerRequest;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;
import org.jboss.logging.Logger;

import java.time.Duration;

import com.aljawas.backend.auth.annotation.Secure;
import static com.aljawas.backend.auth.annotation.Permisos.*;

import java.util.Set;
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
    PermisosUsuarioService permisosUsuarioService;

    @Inject
    DatosUsuarioService datosUsuarioService;

    @Inject
    PasswordAuthService passwordAuthService;

    @Inject
    TokenContrasenaService tokenContrasenaService;

    @Inject
    LimitadorPeticiones limitador;

    @Inject
    EstadosOAuth estadosOAuth;

    private static final Logger log = Logger.getLogger(AuthResource.class);
    
    /**
     * GET /api/auth/oauth/google/login
     * Retorna la URL de login de Google y el state, ligado al dispositivo_id (query, obligatorio).
     * El frontend debe devolver ese state y el mismo dispositivo_id en el callback.
     */
    @GET
    @Path("/oauth/google/login")
    public Response loginGoogle(@QueryParam("dispositivo_id") String dispositivoId) {
        if (dispositivoId == null || dispositivoId.isBlank()) {
            return dispositivoRequerido();
        }
        String state = estadosOAuth.emitir("google", dispositivoId);
        return Response.ok(ApiResponse.success(
                new LoginUrlResponse(oauthService.generarUrlLoginGoogle(state), state), "URL de login generada")).build();
    }
    
    /**
     * GET /api/auth/oauth/facebook/login
     */
    @GET
    @Path("/oauth/facebook/login")
    public Response loginFacebook(@QueryParam("dispositivo_id") String dispositivoId) {
        if (dispositivoId == null || dispositivoId.isBlank()) {
            return dispositivoRequerido();
        }
        String state = estadosOAuth.emitir("facebook", dispositivoId);
        return Response.ok(ApiResponse.success(
                new LoginUrlResponse(oauthService.generarUrlLoginFacebook(state), state), "URL de login generada")).build();
    }
    
    /**
     * GET /api/auth/oauth/apple/login
     */
    @GET
    @Path("/oauth/apple/login")
    public Response loginApple(@QueryParam("dispositivo_id") String dispositivoId) {
        if (dispositivoId == null || dispositivoId.isBlank()) {
            return dispositivoRequerido();
        }
        String state = estadosOAuth.emitir("apple", dispositivoId);
        return Response.ok(ApiResponse.success(
                new LoginUrlResponse(oauthService.generarUrlLoginApple(state), state), "URL de login generada")).build();
    }
    
    /**
     * POST /api/auth/oauth/google/callback
     * El frontend envía el code del callback de Google
     */
    @POST
    @Path("/oauth/google/callback")
    public Response callbackGoogle(OAuthCallbackRequest request,
                                   @Context HttpHeaders headers,
                                   @Context HttpServerRequest httpRequest) {
        Response stateInvalido = validarState(request, "google");
        if (stateInvalido != null) {
            return stateInvalido;
        }
        try {
            String userAgent = headers.getHeaderString("User-Agent");
            String ipAddress = ipCliente(httpRequest);
            
            LoginResponse response = oauthService.procesarCallbackGoogle(
                request.code,
                request.dispositivoId,
                userAgent,
                ipAddress
            );
            
            return Response.ok(ApiResponse.success(response, "Sesión iniciada")).build();
        } catch (Exception e) {
            log.warn("Login OAuth fallido", e);
            return Response.status(Response.Status.UNAUTHORIZED)
                    .entity(ApiResponse.error("OAUTH_FALLIDO", "No se pudo iniciar sesión con el proveedor"))
                    .build();
        }
    }
    
    /**
     * POST /api/auth/oauth/facebook/callback
     */
    @POST
    @Path("/oauth/facebook/callback")
    public Response callbackFacebook(OAuthCallbackRequest request,
                                     @Context HttpHeaders headers,
                                     @Context HttpServerRequest httpRequest) {
        Response stateInvalido = validarState(request, "facebook");
        if (stateInvalido != null) {
            return stateInvalido;
        }
        try {
            String userAgent = headers.getHeaderString("User-Agent");
            String ipAddress = ipCliente(httpRequest);
            
            LoginResponse response = oauthService.procesarCallbackFacebook(
                request.code,
                request.dispositivoId,
                userAgent,
                ipAddress
            );
            
            return Response.ok(ApiResponse.success(response, "Sesión iniciada")).build();
        } catch (Exception e) {
            log.warn("Login OAuth fallido", e);
            return Response.status(Response.Status.UNAUTHORIZED)
                    .entity(ApiResponse.error("OAUTH_FALLIDO", "No se pudo iniciar sesión con el proveedor"))
                    .build();
        }
    }
    
    /**
     * POST /api/auth/oauth/apple/callback
     */
    @POST
    @Path("/oauth/apple/callback")
    public Response callbackApple(OAuthCallbackRequest request,
                                  @Context HttpHeaders headers,
                                  @Context HttpServerRequest httpRequest) {
        Response stateInvalido = validarState(request, "apple");
        if (stateInvalido != null) {
            return stateInvalido;
        }
        try {
            String userAgent = headers.getHeaderString("User-Agent");
            String ipAddress = ipCliente(httpRequest);
            
            LoginResponse response = oauthService.procesarCallbackApple(
                request.code,
                request.dispositivoId,
                userAgent,
                ipAddress
            );
            
            return Response.ok(ApiResponse.success(response, "Sesión iniciada")).build();
        } catch (Exception e) {
            log.warn("Login OAuth fallido", e);
            return Response.status(Response.Status.UNAUTHORIZED)
                    .entity(ApiResponse.error("OAUTH_FALLIDO", "No se pudo iniciar sesión con el proveedor"))
                    .build();
        }
    }
    
    /**
     * POST /api/auth/refresh
     * Refresca el JWT y rota el refresh token: la respuesta trae uno nuevo y el enviado deja de valer.
     */
    @POST
    @Path("/refresh")
    public Response refresh(RefreshTokenRequest request) {
        if (request.refreshToken == null || request.dispositivoId == null) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity(ApiResponse.error("CAMPO_REQUERIDO", "refresh_token y dispositivo_id requeridos"))
                    .build();
        }
        try {
            JwtService.Refresco refresco = jwtService.refrescarJwt(request.refreshToken, request.dispositivoId);
            return Response.ok(ApiResponse.success(
                    new RefreshResponse(refresco.accessToken(), refresco.refreshToken()), "Token refrescado")).build();
        } catch (SecurityException e) {
            return Response.status(Response.Status.UNAUTHORIZED)
                    .entity(ApiResponse.error("REFRESH_INVALIDO", "Refresh fallido: " + e.getMessage()))
                    .build();
        }
    }
    
    /**
     * POST /api/auth/logout
     * Cierra la sesión del dispositivo del JWT: revoca sus refresh tokens
     */
    @POST
    @Path("/logout")
    @Secure(permissions = {AUTH_LOGOUT})
    public Response logout(@Context SecurityContext securityContext) {
        JwtPrincipal principal = (JwtPrincipal) securityContext.getUserPrincipal();
        String dispositivoId = principal.getPayload().dispositivo_id;
        if (dispositivoId == null) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity(ApiResponse.error("PETICION_INVALIDA", "El token no tiene dispositivo_id"))
                    .build();
        }
        jwtService.cerrarSesionDispositivo(principal.getUserId(), dispositivoId);
        return Response.noContent().build();
    }

    /**
     * GET /api/auth/me
     * Devuelve el usuario autenticado con sus datos y permisos actuales
     */
    @GET
    @Path("/me")
    @Secure
    public Response me(@Context SecurityContext securityContext) {
        JwtPrincipal principal = (JwtPrincipal) securityContext.getUserPrincipal();
        DatosUsuario usuario = datosUsuarioService.datosDe(principal.getUserId());
        if (usuario == null || !usuario.activo() || usuario.bloqueado()) {
            return Response.status(Response.Status.UNAUTHORIZED)
                    .entity(ApiResponse.error("USUARIO_NO_DISPONIBLE", "Usuario no disponible"))
                    .build();
        }
        return Response.ok(ApiResponse.success(new MeResponse(
                usuario.usuarioId(),
                usuario.email(),
                usuario.localId(),
                usuario.esGod(),
                permisosUsuarioService.permisosDe(usuario.usuarioId())), "Usuario autenticado")).build();
    }
    
    /**
     * POST /api/auth/login
     * Login con email y contraseña. Devuelve el mismo formato que los logins OAuth.
     */
    @POST
    @Path("/login")
    public Response loginPassword(LoginPasswordRequest request, @Context HttpHeaders headers,
                                  @Context HttpServerRequest httpRequest) {
        if (request == null || request.email == null || request.password == null || request.dispositivoId == null) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity(ApiResponse.error("CAMPO_REQUERIDO", "email, password y dispositivo_id requeridos"))
                    .build();
        }
        String ip = ipCliente(httpRequest);
        Response limitado = limitar("login", ip, request.email);
        if (limitado != null) {
            return limitado;
        }
        return passwordAuthService.autenticar(request.email, request.password)
                .map(usuario -> Response.ok(ApiResponse.success(passwordAuthService.abrirSesion(
                        usuario,
                        request.dispositivoId,
                        headers.getHeaderString("User-Agent"),
                        ip), "Sesión iniciada")).build())
                .orElseGet(() -> Response.status(Response.Status.UNAUTHORIZED)
                        .entity(ApiResponse.error("CREDENCIALES_INCORRECTAS", "Credenciales incorrectas"))
                        .build());
    }

    /**
     * POST /api/auth/recuperar-contrasena
     * Envía el enlace de recuperación. Responde igual exista o no el email, para no revelar cuentas.
     */
    @POST
    @Path("/recuperar-contrasena")
    public Response recuperarContrasena(RecuperarContrasenaRequest request, @Context HttpServerRequest httpRequest) {
        if (request == null || request.email == null || request.email.isBlank()) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity(ApiResponse.error("CAMPO_REQUERIDO", "email requerido"))
                    .build();
        }
        Response limitado = limitar("recuperar-contrasena", ipCliente(httpRequest), request.email);
        if (limitado != null) {
            return limitado;
        }
        try {
            tokenContrasenaService.solicitarRecuperacion(request.email);
        } catch (EmailException e) {
            log.error("No se pudo enviar el enlace de recuperación de contraseña", e);
        }
        return Response.noContent().build();
    }

    /**
     * POST /api/auth/restablecer-contrasena
     * Establece la nueva contraseña con el token recibido por email.
     */
    @POST
    @Path("/restablecer-contrasena")
    public Response restablecerContrasena(RestablecerContrasenaRequest request, @Context HttpServerRequest httpRequest) {
        Response limitado = limitar("restablecer-contrasena", ipCliente(httpRequest), null);
        if (limitado != null) {
            return limitado;
        }
        if (request == null || request.token == null || request.passwordNueva == null) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity(ApiResponse.error("CAMPO_REQUERIDO", "token y password_nueva requeridos"))
                    .build();
        }
        if (request.passwordNueva.length() < PasswordHasher.LONGITUD_MINIMA) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity(ApiResponse.error("CONTRASENA_CORTA", "La contraseña debe tener al menos " + PasswordHasher.LONGITUD_MINIMA + " caracteres"))
                    .build();
        }
        if (!tokenContrasenaService.restablecer(request.token, request.passwordNueva)) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity(ApiResponse.error("ENLACE_INVALIDO", "El enlace no es válido o ha caducado"))
                    .build();
        }
        return Response.noContent().build();
    }

    /**
     * PUT /api/auth/password
     * Cambia la contraseña del usuario autenticado. Requiere la contraseña actual.
     */
    @PUT
    @Path("/password")
    @Secure
    public Response cambiarContrasena(CambiarContrasenaRequest request, @Context SecurityContext securityContext) {
        if (request == null || request.passwordActual == null || request.passwordNueva == null) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity(ApiResponse.error("CAMPO_REQUERIDO", "password_actual y password_nueva requeridos"))
                    .build();
        }
        if (request.passwordNueva.length() < PasswordHasher.LONGITUD_MINIMA) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity(ApiResponse.error("CONTRASENA_CORTA", "La contraseña debe tener al menos " + PasswordHasher.LONGITUD_MINIMA + " caracteres"))
                    .build();
        }
        JwtPrincipal principal = (JwtPrincipal) securityContext.getUserPrincipal();
        if (!passwordAuthService.cambiarContrasena(principal.getUserId(), request.passwordActual, request.passwordNueva)) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity(ApiResponse.error("CONTRASENA_INCORRECTA", "La contraseña actual no es correcta"))
                    .build();
        }
        return Response.noContent().build();
    }

    /**
     * IP del cliente según la conexión. Detrás de un proxy, Quarkus la toma de las cabeceras de reenvío
     * solo si se activa {@code quarkus.http.proxy.*} (ver application.properties); así no se puede falsificar.
     */
    private static String ipCliente(HttpServerRequest httpRequest) {
        if (httpRequest == null || httpRequest.remoteAddress() == null) {
            return "unknown";
        }
        return httpRequest.remoteAddress().hostAddress();
    }

    private static Response dispositivoRequerido() {
        return Response.status(Response.Status.BAD_REQUEST)
                .entity(ApiResponse.error("CAMPO_REQUERIDO", "dispositivo_id requerido"))
                .build();
    }

    /**
     * Comprueba que el callback trae el state que emitimos para ese proveedor y dispositivo (protección CSRF).
     * Devuelve la respuesta de error, o null si es válido.
     */
    private Response validarState(OAuthCallbackRequest request, String proveedor) {
        if (request == null || request.code == null || request.dispositivoId == null) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity(ApiResponse.error("CAMPO_REQUERIDO", "code, state y dispositivo_id requeridos"))
                    .build();
        }
        if (!estadosOAuth.consumir(request.state, proveedor, request.dispositivoId)) {
            log.warnf("Callback OAuth de %s con state inválido o caducado", proveedor);
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity(ApiResponse.error("STATE_INVALIDO", "El inicio de sesión ha caducado o no es válido. Vuelve a intentarlo"))
                    .build();
        }
        return null;
    }

    /** 429 con Retry-After si se ha superado el límite de peticiones; null si se permite. */
    private Response limitar(String operacion, String ip, String email) {
        Duration espera = limitador.registrar(operacion, ip, email);
        if (espera.isZero()) {
            return null;
        }
        log.warnf("Límite de peticiones superado en %s desde %s", operacion, ip);
        return Response.status(Response.Status.TOO_MANY_REQUESTS)
                .header("Retry-After", Math.max(1, espera.toSeconds()))
                .entity(ApiResponse.error("DEMASIADAS_PETICIONES", "Demasiados intentos. Vuelve a intentarlo más tarde"))
                .build();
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

    static class RefreshResponse {
        @JsonProperty("access_token")
        public String accessToken;

        @JsonProperty("token_type")
        public String tokenType = "Bearer";

        @JsonProperty("expires_in")
        public Long expiresIn = 3600L;

        /** Nuevo refresh token: el enviado en la petición ya no vale. */
        @JsonProperty("refresh_token")
        public String refreshToken;

        public RefreshResponse(String accessToken, String refreshToken) {
            this.accessToken = accessToken;
            this.refreshToken = refreshToken;
        }
    }

    static class MeResponse {
        @JsonProperty("usuario_id")
        public Integer usuarioId;

        public String email;

        @JsonProperty("local_id")
        public Integer localId;

        @JsonProperty("es_god")
        public Boolean esGod;

        public Set<String> permissions;

        public MeResponse(Integer usuarioId, String email, Integer localId, Boolean esGod, Set<String> permissions) {
            this.usuarioId = usuarioId;
            this.email = email;
            this.localId = localId;
            this.esGod = esGod;
            this.permissions = permissions;
        }
    }
}
