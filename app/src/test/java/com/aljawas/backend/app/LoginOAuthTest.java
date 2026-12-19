package com.aljawas.backend.app;

import com.aljawas.backend.auth.oauth.AppleOAuthClient;
import com.aljawas.backend.auth.oauth.AppleTokenResponse;
import com.aljawas.backend.auth.oauth.GoogleOAuthClient;
import com.aljawas.backend.auth.oauth.GoogleTokenResponse;
import com.aljawas.backend.auth.oauth.GoogleUserInfo;
import com.aljawas.backend.auth.oauth.GoogleUserInfoClient;
import com.aljawas.backend.users.model.Usuario;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.InjectMock;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.eclipse.microprofile.rest.client.inject.RestClient;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

/**
 * Login OAuth completo por HTTP (state → callback → vinculación → sesión) con los proveedores simulados.
 */
@QuarkusTest
class LoginOAuthTest {

    private static final String DISPOSITIVO = "movil-oauth";

    @InjectMock
    @RestClient
    GoogleOAuthClient google;

    @InjectMock
    @RestClient
    GoogleUserInfoClient googleUserInfo;

    @InjectMock
    @RestClient
    AppleOAuthClient apple;

    @PersistenceContext
    EntityManager em;

    @Test
    void vinculaPorEmailVerificadoYDespuesReconocePorIdDelProveedor() {
        String email = "oauth-" + System.nanoTime() + "@example.com";
        Integer usuarioId = crearUsuario(email, true);
        String sub = "google-" + System.nanoTime();

        // Primera vez: se vincula por email (sin distinguir mayúsculas)
        simularGoogle("code-1", sub, email.toUpperCase(), true);
        callback("google", "code-1").statusCode(200)
            .body("data.usuario_id", equalTo(usuarioId))
            .body("data.nombre", equalTo("Socio " + email))
            .body("data.access_token", notNullValue())
            .body("data.refresh_token", notNullValue());

        // Después: se reconoce por el id de Google aunque el email haya cambiado; no se duplica la cuenta
        simularGoogle("code-2", sub, "otro-email@example.com", true);
        callback("google", "code-2").statusCode(200).body("data.usuario_id", equalTo(usuarioId));
        assertEquals(1L, cuentasVinculadas(usuarioId));
    }

    @Test
    void emailNoVerificadoNoSeVincula() {
        String email = "noverif-" + System.nanoTime() + "@example.com";
        crearUsuario(email, true);
        simularGoogle("code-nv", "google-" + System.nanoTime(), email, false);
        callback("google", "code-nv").statusCode(401).body("error", equalTo("EMAIL_NO_VERIFICADO"));
    }

    @Test
    void emailSinUsuarioNoEntra() {
        simularGoogle("code-desc", "google-" + System.nanoTime(), "nadie-" + System.nanoTime() + "@example.com", true);
        callback("google", "code-desc").statusCode(401).body("error", equalTo("USUARIO_NO_REGISTRADO"));
    }

    @Test
    void usuarioDesactivadoNoEntra() {
        String email = "inactivo-" + System.nanoTime() + "@example.com";
        crearUsuario(email, false);
        simularGoogle("code-in", "google-" + System.nanoTime(), email, true);
        callback("google", "code-in").statusCode(401).body("error", equalTo("USUARIO_NO_DISPONIBLE"));
    }

    @Test
    void unaSegundaCuentaDelMismoProveedorSeRechaza() {
        String email = "doble-" + System.nanoTime() + "@example.com";
        crearUsuario(email, true);
        simularGoogle("code-a", "google-a-" + System.nanoTime(), email, true);
        callback("google", "code-a").statusCode(200);
        simularGoogle("code-b", "google-b-" + System.nanoTime(), email, true);
        callback("google", "code-b").statusCode(409).body("error", equalTo("CUENTA_YA_VINCULADA"));
    }

    @Test
    void codeRechazadoPorElProveedor() {
        when(google.exchangeCodeForToken(eq("code-malo"), any(), any(), any(), any()))
            .thenThrow(new RuntimeException("invalid_grant"));
        callback("google", "code-malo").statusCode(401).body("error", equalTo("OAUTH_FALLIDO"));
    }

    @Test
    void appleCompruebaEmisorYAudiencia() {
        String email = "apple-" + System.nanoTime() + "@example.com";
        Integer usuarioId = crearUsuario(email, true);
        String sub = "apple-" + System.nanoTime();

        simularApple("code-ap", Map.of("iss", "https://appleid.apple.com", "aud", "not-configured",
            "sub", sub, "email", email, "email_verified", "true"));
        callback("apple", "code-ap").statusCode(200).body("data.usuario_id", equalTo(usuarioId));

        simularApple("code-ap-otro", Map.of("iss", "https://evil.example.com", "aud", "not-configured",
            "sub", sub, "email", email, "email_verified", "true"));
        callback("apple", "code-ap-otro").statusCode(401).body("error", equalTo("OAUTH_FALLIDO"));
    }

    private ValidatableResponse callback(String proveedor, String code) {
        String state = given().when().get("/api/auth/oauth/" + proveedor + "/login?dispositivo_id=" + DISPOSITIVO)
            .then().statusCode(200).extract().path("data.state");
        return given().contentType(ContentType.JSON)
            .body(Map.of("code", code, "state", state, "dispositivo_id", DISPOSITIVO))
            .when().post("/api/auth/oauth/" + proveedor + "/callback")
            .then();
    }

    private void simularGoogle(String code, String sub, String email, boolean verificado) {
        GoogleTokenResponse token = new GoogleTokenResponse();
        token.accessToken = "at-" + code;
        token.expiresIn = 3600;
        when(google.exchangeCodeForToken(eq(code), any(), any(), any(), any())).thenReturn(token);
        GoogleUserInfo info = new GoogleUserInfo();
        info.sub = sub;
        info.email = email;
        info.emailVerified = verificado;
        info.name = "Nombre en Google";
        when(googleUserInfo.getUserInfo("Bearer at-" + code)).thenReturn(info);
    }

    private void simularApple(String code, Map<String, Object> claims) {
        AppleTokenResponse token = new AppleTokenResponse();
        token.accessToken = "at-" + code;
        token.idToken = jwtSinFirmar(claims);
        when(apple.exchangeCodeForToken(eq(code), anyString(), anyString(), anyString(), anyString())).thenReturn(token);
    }

    private static String jwtSinFirmar(Map<String, Object> claims) {
        StringBuilder json = new StringBuilder("{");
        claims.forEach((k, v) -> json.append(json.length() > 1 ? "," : "").append('"').append(k).append("\":\"").append(v).append('"'));
        json.append(",\"iat\":1700000000,\"exp\":4100000000}");
        Base64.Encoder b64 = Base64.getUrlEncoder().withoutPadding();
        return b64.encodeToString("{\"alg\":\"none\"}".getBytes(StandardCharsets.UTF_8)) + "."
            + b64.encodeToString(json.toString().getBytes(StandardCharsets.UTF_8)) + ".firma";
    }

    private Integer crearUsuario(String email, boolean activo) {
        return QuarkusTransaction.requiringNew().call(() -> {
            Integer localId = ((Number) em.createNativeQuery(
                    "INSERT INTO locales (codigo, nombre) VALUES (:codigo, :codigo) RETURNING id")
                .setParameter("codigo", "OAUTH-" + System.nanoTime())
                .getSingleResult()).intValue();
            Usuario usuario = new Usuario("Socio " + email, email, localId);
            usuario.setActivo(activo);
            em.persist(usuario);
            em.flush();
            return usuario.getId();
        });
    }

    private long cuentasVinculadas(Integer usuarioId) {
        return ((Number) em.createNativeQuery("SELECT COUNT(*) FROM oauth_tokens WHERE usuario_id = :id")
            .setParameter("id", usuarioId).getSingleResult()).longValue();
    }
}
