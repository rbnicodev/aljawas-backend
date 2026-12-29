package com.aljawas.backend.app;

import com.aljawas.backend.shared.security.PasswordHasher;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;

/** Login, refresh y me por HTTP: las respuestas de éxito de auth van en {success, data, message}. */
@QuarkusTest
class FlujoAuthHttpTest {

    private static final String CLAVE = "clave-correcta-1";

    @PersistenceContext
    EntityManager em;

    @Test
    void loginRefreshYMeDevuelvenElSobreComun() {
        String email = "flujo-" + System.nanoTime() + "@example.com";
        crearUsuario(email);

        var login = given().contentType(ContentType.JSON)
            .body("{\"email\":\"" + email + "\",\"password\":\"" + CLAVE + "\",\"dispositivo_id\":\"disp-flujo\"}")
            .when().post("/api/auth/login")
            .then().statusCode(200)
            .body("success", equalTo(true))
            .body("data.access_token", notNullValue())
            .body("data.email", equalTo(email))
            .extract();
        String refresh = login.path("data.refresh_token");

        String accessToken = given().contentType(ContentType.JSON)
            .body("{\"refresh_token\":\"" + refresh + "\",\"dispositivo_id\":\"disp-flujo\"}")
            .when().post("/api/auth/refresh")
            .then().statusCode(200)
            .body("success", equalTo(true))
            .body("data.refresh_token", notNullValue())
            .extract().path("data.access_token");

        given().header("Authorization", "Bearer " + accessToken)
            .when().get("/api/auth/me")
            .then().statusCode(200)
            .body("success", equalTo(true))
            .body("data.email", equalTo(email))
            .body("data.nombre", equalTo("Flujo"))
            .body("data.local_nombre", notNullValue());
    }

    /** Los emails se guardan en minúsculas, pero cada uno lo escribe como quiere. */
    @Test
    void elEmailNoDistingueMayusculas() {
        String email = "mayus-" + System.nanoTime() + "@example.com";
        crearUsuario(email);
        entrar("Mayus" + email.substring(5), CLAVE, "movil").then().statusCode(200).body("data.email", equalTo(email));
    }

    @Test
    void cambiarLaContrasenaCierraLosDemasDispositivos() {
        String email = "cambio-" + System.nanoTime() + "@example.com";
        crearUsuario(email);
        String movil = "movil-" + email;
        String otro = "otro-" + email;
        Response sesion = entrar(email, CLAVE, movil);
        String refreshOtro = entrar(email, CLAVE, otro).path("data.refresh_token");

        given().contentType(ContentType.JSON).header("Authorization", "Bearer " + sesion.path("data.access_token"))
            .body(Map.of("password_actual", CLAVE, "password_nueva", "clave-nueva-1"))
            .put("/api/auth/password").then().statusCode(204);

        refrescar(refreshOtro, otro).then().statusCode(401);
        refrescar(sesion.path("data.refresh_token"), movil).then().statusCode(200);
        entrar(email, "clave-nueva-1", otro).then().statusCode(200);
    }

    private static Response entrar(String email, String clave, String dispositivo) {
        return given().contentType(ContentType.JSON)
            .body(Map.of("email", email, "password", clave, "dispositivo_id", dispositivo)).post("/api/auth/login");
    }

    private static Response refrescar(String token, String dispositivo) {
        return given().contentType(ContentType.JSON)
            .body(Map.of("refresh_token", token, "dispositivo_id", dispositivo)).post("/api/auth/refresh");
    }

    private void crearUsuario(String email) {
        QuarkusTransaction.requiringNew().run(() -> {
            Integer localId = ((Number) em.createNativeQuery(
                    "INSERT INTO locales (codigo, nombre) VALUES (:c, :c) RETURNING id")
                .setParameter("c", "FLUJO-" + System.nanoTime()).getSingleResult()).intValue();
            em.createNativeQuery("INSERT INTO usuarios (nombre, email, local_id, es_god, activo, contrasena_hash, fecha_creacion) "
                    + "VALUES ('Flujo', :email, :local, false, true, :hash, now())")
                .setParameter("email", email).setParameter("local", localId)
                .setParameter("hash", PasswordHasher.hash(CLAVE)).executeUpdate();
        });
    }
}
