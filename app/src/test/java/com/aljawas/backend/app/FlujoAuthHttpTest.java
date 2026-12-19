package com.aljawas.backend.app;

import com.aljawas.backend.shared.security.PasswordHasher;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.Test;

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
        QuarkusTransaction.requiringNew().run(() -> {
            Integer localId = ((Number) em.createNativeQuery(
                    "INSERT INTO locales (codigo, nombre) VALUES (:c, :c) RETURNING id")
                .setParameter("c", "FLUJO-" + System.nanoTime()).getSingleResult()).intValue();
            em.createNativeQuery("INSERT INTO usuarios (nombre, email, local_id, es_god, activo, contrasena_hash, fecha_creacion) "
                    + "VALUES ('Flujo', :email, :local, false, true, :hash, now())")
                .setParameter("email", email).setParameter("local", localId)
                .setParameter("hash", PasswordHasher.hash(CLAVE)).executeUpdate();
        });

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
}
