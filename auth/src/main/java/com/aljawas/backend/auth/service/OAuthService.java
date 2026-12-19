package com.aljawas.backend.auth.service;

import com.aljawas.backend.auth.dto.LoginResponse;
import com.aljawas.backend.auth.model.OAuthToken;
import com.aljawas.backend.auth.model.RefreshToken;
import com.aljawas.backend.auth.model.SesionActiva;
import com.aljawas.backend.auth.oauth.*;
import com.aljawas.backend.auth.util.JwtParser;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.rest.client.inject.RestClient;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Set;

/**
 * Servicio para manejar autenticación OAuth con proveedores externos
 * (Google, Facebook, Apple)
 */
@ApplicationScoped
public class OAuthService {
    
    private static final Logger log = LoggerFactory.getLogger(OAuthService.class);
    
    @Inject
    JwtService jwtService;

    @Inject
    PermisosUsuarioService permisosUsuarioService;

    @Inject
    DatosUsuarioService datosUsuarioService;

    /**
     * local_id y es_god se leen siempre de BBDD. es_god solo lo asigna la BBDD (primer usuario).
     */
    private DatosUsuarioService.DatosUsuario datosDe(Integer usuarioId) {
        DatosUsuarioService.DatosUsuario datos = datosUsuarioService.datosDe(usuarioId);
        if (datos == null) {
            throw new IllegalStateException("Usuario no encontrado tras OAuth: " + usuarioId);
        }
        return datos;
    }
    
    @RestClient
    GoogleOAuthClient googleOAuthClient;

    @RestClient
    GoogleUserInfoClient googleUserInfoClient;
    
    @RestClient
    FacebookOAuthClient facebookOAuthClient;
    
    @RestClient
    AppleOAuthClient appleOAuthClient;
    
    @ConfigProperty(name = "quarkus.oidc.google.client-id", defaultValue = "not-configured")
    String googleClientId;
    
    @ConfigProperty(name = "quarkus.oidc.google.credentials.secret", defaultValue = "not-configured")
    String googleClientSecret;
    
    @ConfigProperty(name = "quarkus.oidc.facebook.client-id", defaultValue = "not-configured")
    String facebookClientId;
    
    @ConfigProperty(name = "quarkus.oidc.facebook.credentials.secret", defaultValue = "not-configured")
    String facebookClientSecret;
    
    @ConfigProperty(name = "quarkus.oidc.apple.client-id", defaultValue = "not-configured")
    String appleClientId;
    
    @ConfigProperty(name = "quarkus.oidc.apple.credentials.secret", defaultValue = "not-configured")
    String appleClientSecret;
    
    @ConfigProperty(name = "aljawas.oauth.redirect-base-url", defaultValue = "http://localhost:4321")
    String redirectBaseUrl;

    /**
     * El proveedor redirige al frontend, que envía el code al backend (POST /api/auth/oauth/{provider}/callback).
     * Debe coincidir con la URI registrada en la consola de cada proveedor.
     */
    private String redirectUri(String provider) {
        return redirectBaseUrl + "/login/callback/" + provider;
    }
    
    /**
     * Procesa el callback de OAuth de Google
     */
    public LoginResponse procesarCallbackGoogle(String code, String dispositivoId, 
                                               String userAgent, String ipAddress) {
        try {
            log.info("Processing Google OAuth callback for device: {}", dispositivoId);
            
            // 1. Intercambiar code por token
            String redirectUri = redirectUri("google");
            GoogleTokenResponse tokenResponse = googleOAuthClient.exchangeCodeForToken(
                    code,
                    googleClientId,
                    googleClientSecret,
                    redirectUri,
                    "authorization_code"
            );
            
            if (tokenResponse == null || tokenResponse.accessToken == null) {
                throw new RuntimeException("No access token received from Google");
            }
            
            log.debug("Successfully obtained Google access token");
            
            // 2. Obtener información del usuario
            GoogleUserInfo userInfo = googleUserInfoClient.getUserInfo(
                    "Bearer " + tokenResponse.accessToken
            );
            
            if (userInfo == null || userInfo.sub == null) {
                throw new RuntimeException("No user info received from Google");
            }
            
            log.info("Retrieved Google user info: email={}, sub={}", userInfo.email, userInfo.sub);
            
            // 3. Crear/actualizar usuario (placeholder - requiere usuario repository)
            Integer usuarioId = crearOActualizarUsuario(
                    "google",
                    userInfo.sub,
                    userInfo.email,
                    userInfo.name,
                    userInfo.picture
            );
            
            // 4. Guardar OAuth token en BD
            guardarOAuthToken("google", userInfo, tokenResponse, usuarioId);
            
            // 5. Generar JWT y refresh token interno
            RefreshToken refreshToken = jwtService.generarRefreshToken(
                    usuarioId,
                    dispositivoId,
                    userAgent,
                    ipAddress
            );
            
            String jwt = jwtService.generarJwt(
                    usuarioId,
                    userInfo.email,
                    datosDe(usuarioId).localId(),
                    datosDe(usuarioId).esGod(),
                    permisosUsuarioService.permisosDe(usuarioId),
                    dispositivoId
            );
            
            jwtService.crearSesion(usuarioId, dispositivoId, userAgent, ipAddress, jwt);
            
            log.info("Successfully authenticated Google user: usuarioId={}", usuarioId);
            
            return new LoginResponse(
                    jwt,
                    refreshToken.tokenEnClaro,
                    usuarioId,
                    userInfo.email,
                    userInfo.name,
                    datosDe(usuarioId).localId(),
                    datosDe(usuarioId).esGod(),
                    permisosUsuarioService.permisosDe(usuarioId)
            );
            
        } catch (Exception e) {
            log.error("Error processing Google OAuth callback", e);
            throw new RuntimeException("Google authentication failed: " + e.getMessage(), e);
        }
    }
    
    /**
     * Procesa el callback de OAuth de Facebook
     */
    public LoginResponse procesarCallbackFacebook(String code, String dispositivoId,
                                                 String userAgent, String ipAddress) {
        try {
            log.info("Processing Facebook OAuth callback for device: {}", dispositivoId);
            
            // 1. Intercambiar code por token
            String redirectUri = redirectUri("facebook");
            FacebookTokenResponse tokenResponse = facebookOAuthClient.exchangeCodeForToken(
                    facebookClientId,
                    facebookClientSecret,
                    redirectUri,
                    code
            );
            
            if (tokenResponse == null || tokenResponse.accessToken == null) {
                throw new RuntimeException("No access token received from Facebook");
            }
            
            log.debug("Successfully obtained Facebook access token");
            
            // 2. Obtener información del usuario
            FacebookUserInfo userInfo = facebookOAuthClient.getUserInfo(
                    tokenResponse.accessToken,
                    "id,name,email,picture"
            );
            
            if (userInfo == null || userInfo.id == null) {
                throw new RuntimeException("No user info received from Facebook");
            }
            
            log.info("Retrieved Facebook user info: email={}, id={}", userInfo.email, userInfo.id);
            
            // 3. Crear/actualizar usuario
            Integer usuarioId = crearOActualizarUsuario(
                    "facebook",
                    userInfo.id,
                    userInfo.email,
                    userInfo.name,
                    userInfo.picture != null && userInfo.picture.data != null ? 
                        userInfo.picture.data.url : null
            );
            
            // 4. Guardar OAuth token en BD
            OAuthToken oauthToken = new OAuthToken();
            oauthToken.usuarioId = usuarioId;
            oauthToken.proveedor = "facebook";
            oauthToken.proveedorUsuarioId = userInfo.id;
            oauthToken.accessToken = tokenResponse.accessToken;
            oauthToken.refreshToken = null;  // Facebook no devuelve refresh token
            oauthToken.tokenType = tokenResponse.tokenType;
            oauthToken.expiresIn = tokenResponse.expiresIn;
            oauthToken.emailProveedor = userInfo.email;
            oauthToken.nombreProveedor = userInfo.name;
            if (userInfo.picture != null && userInfo.picture.data != null) {
                oauthToken.fotoUrl = userInfo.picture.data.url;
            }
            oauthToken.creadoEn = LocalDateTime.now();
            if (tokenResponse.expiresIn != null) {
                oauthToken.expiraEn = LocalDateTime.now().plusSeconds(tokenResponse.expiresIn);
            }
            oauthToken.persist();
            
            // 5. Generar JWT y refresh token interno
            RefreshToken refreshToken = jwtService.generarRefreshToken(
                    usuarioId,
                    dispositivoId,
                    userAgent,
                    ipAddress
            );
            
            String jwt = jwtService.generarJwt(
                    usuarioId,
                    userInfo.email,
                    datosDe(usuarioId).localId(),
                    datosDe(usuarioId).esGod(),
                    permisosUsuarioService.permisosDe(usuarioId),
                    dispositivoId
            );
            
            jwtService.crearSesion(usuarioId, dispositivoId, userAgent, ipAddress, jwt);
            
            log.info("Successfully authenticated Facebook user: usuarioId={}", usuarioId);
            
            return new LoginResponse(
                    jwt,
                    refreshToken.tokenEnClaro,
                    usuarioId,
                    userInfo.email,
                    userInfo.name,
                    datosDe(usuarioId).localId(),
                    datosDe(usuarioId).esGod(),
                    permisosUsuarioService.permisosDe(usuarioId)
            );
            
        } catch (Exception e) {
            log.error("Error processing Facebook OAuth callback", e);
            throw new RuntimeException("Facebook authentication failed: " + e.getMessage(), e);
        }
    }
    
    /**
     * Procesa el callback de OAuth de Apple
     */
    public LoginResponse procesarCallbackApple(String code, String dispositivoId,
                                              String userAgent, String ipAddress) {
        try {
            log.info("Processing Apple OAuth callback for device: {}", dispositivoId);
            
            // 1. Intercambiar code por token
            AppleTokenResponse tokenResponse = appleOAuthClient.exchangeCodeForToken(
                    code,
                    appleClientId,
                    appleClientSecret,
                    "authorization_code"
            );
            
            if (tokenResponse == null || tokenResponse.accessToken == null) {
                throw new RuntimeException("No access token received from Apple");
            }
            
            log.debug("Successfully obtained Apple access token");
            
            // 2. Parsear id_token para obtener info del usuario
            // Apple retorna información en el id_token (JWT)
            AppleUserInfo userInfo = parseAppleIdToken(tokenResponse.idToken);
            
            if (userInfo == null || userInfo.sub == null) {
                throw new RuntimeException("No user info in Apple id_token");
            }
            
            log.info("Retrieved Apple user info: email={}, sub={}", userInfo.email, userInfo.sub);
            
            // 3. Crear/actualizar usuario
            Integer usuarioId = crearOActualizarUsuario(
                    "apple",
                    userInfo.sub,
                    userInfo.email,
                    userInfo.fullName,
                    null  // Apple no proporciona foto de perfil
            );
            
            // 4. Guardar OAuth token en BD
            OAuthToken oauthToken = new OAuthToken();
            oauthToken.usuarioId = usuarioId;
            oauthToken.proveedor = "apple";
            oauthToken.proveedorUsuarioId = userInfo.sub;
            oauthToken.accessToken = tokenResponse.accessToken;
            oauthToken.refreshToken = tokenResponse.refreshToken;
            oauthToken.idToken = tokenResponse.idToken;
            oauthToken.tokenType = tokenResponse.tokenType;
            oauthToken.expiresIn = tokenResponse.expiresIn;
            oauthToken.emailProveedor = userInfo.email;
            oauthToken.creadoEn = LocalDateTime.now();
            if (tokenResponse.expiresIn != null) {
                oauthToken.expiraEn = LocalDateTime.now().plusSeconds(tokenResponse.expiresIn);
            }
            oauthToken.persist();
            
            // 5. Generar JWT y refresh token interno
            RefreshToken refreshToken = jwtService.generarRefreshToken(
                    usuarioId,
                    dispositivoId,
                    userAgent,
                    ipAddress
            );
            
            String jwt = jwtService.generarJwt(
                    usuarioId,
                    userInfo.email,
                    datosDe(usuarioId).localId(),
                    datosDe(usuarioId).esGod(),
                    permisosUsuarioService.permisosDe(usuarioId),
                    dispositivoId
            );
            
            jwtService.crearSesion(usuarioId, dispositivoId, userAgent, ipAddress, jwt);
            
            log.info("Successfully authenticated Apple user: usuarioId={}", usuarioId);
            
            return new LoginResponse(
                    jwt,
                    refreshToken.tokenEnClaro,
                    usuarioId,
                    userInfo.email,
                    userInfo.fullName,
                    datosDe(usuarioId).localId(),
                    datosDe(usuarioId).esGod(),
                    permisosUsuarioService.permisosDe(usuarioId)
            );
            
        } catch (Exception e) {
            log.error("Error processing Apple OAuth callback", e);
            throw new RuntimeException("Apple authentication failed: " + e.getMessage(), e);
        }
    }
    
    /**
     * Crea o actualiza un usuario basado en datos de OAuth
     * PLACEHOLDER: Requiere acceso a Usuario repository del módulo users
     */
    public Integer crearOActualizarUsuario(String proveedor, String proveedorUsuarioId, 
                                          String email, String nombre, String fotoUrl) {
        // Buscar si ya existe OAuth token para este proveedor + usuario
        OAuthToken oauthToken = OAuthToken.findByProveedorUsuarioId(proveedor, proveedorUsuarioId);
        
        if (oauthToken != null) {
            log.debug("User already exists for {}:{}", proveedor, proveedorUsuarioId);
            return oauthToken.usuarioId;
        }
        
        // Sin registro previo no se crea el usuario automáticamente: el acceso queda denegado
        throw new SecurityException("Usuario no registrado para " + proveedor);
    }
    
    /**
     * Parsea el id_token (JWT) de Apple para extraer info del usuario
     */
    private AppleUserInfo parseAppleIdToken(String idToken) {
        try {
            Map<String, Object> claims = JwtParser.parseJwtClaims(idToken);
            
            AppleUserInfo userInfo = new AppleUserInfo();
            userInfo.sub = (String) claims.get("sub");
            userInfo.email = (String) claims.get("email");
            userInfo.emailVerified = (Boolean) claims.getOrDefault("email_verified", false);
            userInfo.audience = (String) claims.get("aud");
            userInfo.issuer = (String) claims.get("iss");
            
            Long iat = ((Number) claims.get("iat")).longValue();
            Long exp = ((Number) claims.get("exp")).longValue();
            userInfo.issuedAt = iat;
            userInfo.expiresAt = exp;
            
            log.debug("Successfully parsed Apple id_token");
            return userInfo;
        } catch (Exception e) {
            log.error("Error parsing Apple id_token", e);
            throw new RuntimeException("Failed to parse Apple id_token: " + e.getMessage(), e);
        }
    }
    
    /**
     * Guarda el OAuth token en la base de datos
     */
    private void guardarOAuthToken(String proveedor, GoogleUserInfo userInfo, 
                                   GoogleTokenResponse tokenResponse, Integer usuarioId) {
        OAuthToken oauthToken = new OAuthToken();
        oauthToken.usuarioId = usuarioId;
        oauthToken.proveedor = proveedor;
        oauthToken.proveedorUsuarioId = userInfo.sub;
        oauthToken.accessToken = tokenResponse.accessToken;
        oauthToken.refreshToken = tokenResponse.refreshToken;
        oauthToken.idToken = tokenResponse.idToken;
        oauthToken.tokenType = tokenResponse.tokenType;
        oauthToken.expiresIn = tokenResponse.expiresIn;
        oauthToken.scope = tokenResponse.scope;
        oauthToken.emailProveedor = userInfo.email;
        oauthToken.nombreProveedor = userInfo.name;
        oauthToken.fotoUrl = userInfo.picture;
        oauthToken.creadoEn = LocalDateTime.now();
        if (tokenResponse.expiresIn != null) {
            oauthToken.expiraEn = LocalDateTime.now().plusSeconds(tokenResponse.expiresIn);
        }
        oauthToken.persist();
        log.debug("Saved OAuth token for {}:{}", proveedor, userInfo.sub);
    }
    
    /**
     * Generar URL de login OAuth para un proveedor
     */
    public String generarUrlLoginGoogle(String state) {
        return String.format(
            "https://accounts.google.com/o/oauth2/v2/auth?client_id=%s&redirect_uri=%s&response_type=code&scope=openid%%20profile%%20email&state=%s",
            googleClientId,
            urlEncoded(redirectUri("google")),
            state
        );
    }
    
    public String generarUrlLoginFacebook(String state) {
        return String.format(
            "https://www.facebook.com/v18.0/dialog/oauth?client_id=%s&redirect_uri=%s&scope=public_profile,email&state=%s",
            facebookClientId,
            urlEncoded(redirectUri("facebook")),
            state
        );
    }
    
    public String generarUrlLoginApple(String state) {
        return String.format(
            "https://appleid.apple.com/auth/authorize?client_id=%s&redirect_uri=%s&response_type=code&scope=openid%%20email&state=%s",
            appleClientId,
            urlEncoded(redirectUri("apple")),
            state
        );
    }
    
    private String urlEncoded(String url) {
        return url.replace(":", "%3A").replace("/", "%2F");
    }
}
