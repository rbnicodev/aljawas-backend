package com.aljawas.backend.app;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;

/** Fuera de la instalación de demo (como en producción), las credenciales públicas de la demo no abren nada. */
@QuarkusTest
class DemoDesactivadaTest {

    @Test
    void enProduccionLaDemoNoExiste() {
        for (String email : new String[]{"socio@demo", "junta@demo"}) {
            given().contentType(ContentType.JSON)
                .body(Map.of("email", email, "password", "demo", "dispositivo_id", "disp-demo-off"))
                .post("/api/auth/login").then().statusCode(401).body("error", equalTo("CREDENCIALES_INCORRECTAS"));
        }
    }
}
