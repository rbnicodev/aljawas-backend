package com.aljawas.backend.auth.service;

import com.aljawas.backend.auth.dto.LoginResponse;
import com.aljawas.backend.auth.oauth.AppleOAuthClient;
import com.aljawas.backend.auth.oauth.AppleTokenResponse;
import com.aljawas.backend.auth.oauth.FacebookOAuthClient;
import com.aljawas.backend.auth.oauth.FacebookTokenResponse;
import com.aljawas.backend.auth.oauth.FacebookUserInfo;
import com.aljawas.backend.auth.oauth.GoogleOAuthClient;
import com.aljawas.backend.auth.oauth.GoogleTokenResponse;
import com.aljawas.backend.auth.oauth.GoogleUserInfo;
import com.aljawas.backend.auth.oauth.GoogleUserInfoClient;
import com.aljawas.backend.auth.service.CuentasOAuthService.PerfilOAuth;
import com.aljawas.backend.auth.service.CuentasOAuthService.TokensProveedor;
import com.aljawas.backend.auth.service.PasswordAuthService.UsuarioAutenticado;
import com.aljawas.backend.auth.util.JwtParser;
import com.aljawas.backend.shared.error.ApiException;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.eclipse.microprofile.rest.client.inject.RestClient;
import org.jboss.logging.Logger;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Login con proveedores OAuth (Google, Facebook, Apple).
 * <p>
 * Cada proveedor solo aporta cómo canjear el {@code code} y leer el perfil del usuario; la asociación con el
 * usuario de Aljawas ({@link CuentasOAuthService}) y la apertura de sesión son comunes y las mismas que en el
 * login con contraseña.
 */
@ApplicationScoped
public class OAuthService {

    private static final Logger log = Logger.getLogger(OAuthService.class);
    private static final String EMISOR_APPLE = "https://appleid.apple.com";

    @Inject
    CuentasOAuthService cuentas;

    @Inject
    PasswordAuthService sesiones;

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

    public LoginResponse procesarCallbackGoogle(String code, String dispositivoId, String userAgent, String ip) {
        GoogleTokenResponse token = llamarProveedor("google", () -> googleOAuthClient.exchangeCodeForToken(
            code, googleClientId, googleClientSecret, redirectUri("google"), "authorization_code"));
        if (token == null || token.accessToken == null) {
            throw fallo("google", "sin access token");
        }
        GoogleUserInfo info = llamarProveedor("google", () -> googleUserInfoClient.getUserInfo("Bearer " + token.accessToken));
        if (info == null || info.sub == null) {
            throw fallo("google", "sin datos de usuario");
        }
        PerfilOAuth perfil = new PerfilOAuth("google", info.sub, info.email,
            Boolean.TRUE.equals(info.emailVerified), info.name, info.picture);
        return iniciarSesion(perfil, new TokensProveedor(token.accessToken, token.refreshToken, token.idToken,
            token.tokenType, token.expiresIn, token.scope), dispositivoId, userAgent, ip);
    }

    public LoginResponse procesarCallbackFacebook(String code, String dispositivoId, String userAgent, String ip) {
        FacebookTokenResponse token = llamarProveedor("facebook", () -> facebookOAuthClient.exchangeCodeForToken(
            facebookClientId, facebookClientSecret, redirectUri("facebook"), code));
        if (token == null || token.accessToken == null) {
            throw fallo("facebook", "sin access token");
        }
        FacebookUserInfo info = llamarProveedor("facebook",
            () -> facebookOAuthClient.getUserInfo(token.accessToken, "id,name,email,picture"));
        if (info == null || info.id == null) {
            throw fallo("facebook", "sin datos de usuario");
        }
        String foto = info.picture != null && info.picture.data != null ? info.picture.data.url : null;
        // Facebook solo devuelve el email si está confirmado en la cuenta
        PerfilOAuth perfil = new PerfilOAuth("facebook", info.id, info.email, info.email != null, info.name, foto);
        return iniciarSesion(perfil, new TokensProveedor(token.accessToken, null, null, token.tokenType,
            token.expiresIn, null), dispositivoId, userAgent, ip);
    }

    public LoginResponse procesarCallbackApple(String code, String dispositivoId, String userAgent, String ip) {
        AppleTokenResponse token = llamarProveedor("apple", () -> appleOAuthClient.exchangeCodeForToken(
            code, appleClientId, appleClientSecret, redirectUri("apple"), "authorization_code"));
        if (token == null || token.idToken == null) {
            throw fallo("apple", "sin id_token");
        }
        // El id_token llega directamente de Apple por TLS a cambio del code y el secreto: basta comprobar emisor
        // y audiencia (OpenID Connect Core 3.1.3.7)
        Map<String, Object> claims = llamarProveedor("apple", () -> JwtParser.parseJwtClaims(token.idToken));
        if (!EMISOR_APPLE.equals(claims.get("iss")) || !appleClientId.equals(claims.get("aud"))) {
            throw fallo("apple", "id_token con emisor o audiencia inesperados");
        }
        if (!(claims.get("exp") instanceof Number exp) || exp.longValue() < java.time.Instant.now().getEpochSecond()) {
            throw fallo("apple", "id_token caducado");
        }
        String sub = (String) claims.get("sub");
        if (sub == null) {
            throw fallo("apple", "id_token sin sub");
        }
        // Apple envía email_verified como booleano o como texto "true"
        boolean verificado = "true".equals(String.valueOf(claims.get("email_verified")));
        PerfilOAuth perfil = new PerfilOAuth("apple", sub, (String) claims.get("email"), verificado, null, null);
        return iniciarSesion(perfil, new TokensProveedor(token.accessToken, token.refreshToken, token.idToken,
            token.tokenType, token.expiresIn, null), dispositivoId, userAgent, ip);
    }

    private LoginResponse iniciarSesion(PerfilOAuth perfil, TokensProveedor tokens, String dispositivoId,
                                        String userAgent, String ip) {
        UsuarioAutenticado usuario = cuentas.vincular(perfil, tokens);
        log.infof("Login con %s del usuario %d", perfil.proveedor(), usuario.usuarioId());
        return sesiones.abrirSesion(usuario, dispositivoId, userAgent, ip);
    }

    /** Cualquier fallo al hablar con el proveedor (code inválido, credenciales mal configuradas, red) es OAUTH_FALLIDO. */
    private static <T> T llamarProveedor(String proveedor, Supplier<T> llamada) {
        try {
            return llamada.get();
        } catch (RuntimeException e) {
            log.warnf(e, "Error llamando a %s", proveedor);
            throw fallo(proveedor, e.getMessage());
        }
    }

    private static ApiException fallo(String proveedor, String detalle) {
        log.warnf("Login con %s fallido: %s", proveedor, detalle);
        return new ApiException(Response.Status.UNAUTHORIZED, "OAUTH_FALLIDO",
            "No se pudo iniciar sesión con el proveedor");
    }

    /**
     * El proveedor redirige al frontend, que envía el code al backend (POST /api/auth/oauth/{provider}/callback).
     * Debe coincidir con la URI registrada en la consola de cada proveedor.
     */
    private String redirectUri(String proveedor) {
        return redirectBaseUrl + "/login/callback/" + proveedor;
    }

    /**
     * Proveedores con credenciales configuradas, en orden fijo. El frontend solo muestra estos botones.
     */
    public java.util.List<String> proveedoresConfigurados() {
        java.util.List<String> lista = new java.util.ArrayList<>();
        if (configurado(googleClientId, googleClientSecret)) {
            lista.add("google");
        }
        if (configurado(appleClientId, appleClientSecret)) {
            lista.add("apple");
        }
        if (configurado(facebookClientId, facebookClientSecret)) {
            lista.add("facebook");
        }
        return lista;
    }

    private static boolean configurado(String clientId, String secreto) {
        return clientId != null && !clientId.isBlank() && !"not-configured".equals(clientId)
            && secreto != null && !secreto.isBlank() && !"not-configured".equals(secreto);
    }

    public String generarUrlLoginGoogle(String state) {
        return "https://accounts.google.com/o/oauth2/v2/auth?client_id=" + codificar(googleClientId)
            + "&redirect_uri=" + codificar(redirectUri("google"))
            + "&response_type=code&scope=openid%20profile%20email&state=" + codificar(state);
    }

    public String generarUrlLoginFacebook(String state) {
        return "https://www.facebook.com/v18.0/dialog/oauth?client_id=" + codificar(facebookClientId)
            + "&redirect_uri=" + codificar(redirectUri("facebook"))
            + "&scope=public_profile,email&state=" + codificar(state);
    }

    public String generarUrlLoginApple(String state) {
        return "https://appleid.apple.com/auth/authorize?client_id=" + codificar(appleClientId)
            + "&redirect_uri=" + codificar(redirectUri("apple"))
            + "&response_type=code&scope=openid%20email&state=" + codificar(state);
    }

    private static String codificar(String valor) {
        return URLEncoder.encode(String.valueOf(valor), StandardCharsets.UTF_8);
    }
}
