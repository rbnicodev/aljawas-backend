package com.aljawas.backend.app;

import com.aljawas.backend.auth.service.JwtService;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;

/** Todas las respuestas de error comparten el formato {success: false, error, message}. */
@QuarkusTest
class FormatoErrorTest {

    @Inject
    JwtService jwtService;

    @Test
    void validacionFallida() {
        String god = jwtService.generarJwt(1, "god@aljawas.local", null, true, Set.of(), "test-device");
        given().header("Authorization", "Bearer " + god)
            .contentType(ContentType.JSON).body("{}")
            .when().post("/api/locales")
            .then().statusCode(400).contentType(ContentType.JSON)
            .body("success", equalTo(false))
            .body("error", equalTo("DATOS_INVALIDOS"))
            .body("message", containsString("codigo es obligatorio"));
    }

    @Test
    void rutaInexistente() {
        given().when().get("/api/no-existe")
            .then().statusCode(404).contentType(ContentType.JSON)
            .body("success", equalTo(false))
            .body("error", equalTo("NO_ENCONTRADO"))
            .body("message", notNullValue());
    }

    @Test
    void jsonMalFormado() {
        given().contentType(ContentType.JSON).body("{esto no es json")
            .when().post("/api/auth/login")
            .then().statusCode(400)
            .body("success", equalTo(false))
            .body("error", equalTo("JSON_INVALIDO"));
    }

    @Test
    void sinAutenticar() {
        given().when().get("/api/users")
            .then().statusCode(401).contentType(ContentType.JSON)
            .body("success", equalTo(false))
            .body("error", equalTo("NO_AUTENTICADO"));
    }

    @Test
    void tokenInvalido() {
        given().header("Authorization", "Bearer no.es.valido")
            .when().get("/api/users")
            .then().statusCode(401)
            .body("error", equalTo("NO_AUTENTICADO"));
    }

    @Test
    void erroresDeAuthUsanElMismoFormato() {
        given().contentType(ContentType.JSON)
            .body("{\"email\":\"nadie-" + System.nanoTime() + "@example.com\",\"password\":\"x\",\"dispositivo_id\":\"d\"}")
            .when().post("/api/auth/login")
            .then().statusCode(401)
            .body("success", equalTo(false))
            .body("error", equalTo("CREDENCIALES_INCORRECTAS"));
    }

    @Test
    void metodoNoPermitido() {
        given().when().delete("/api/auth/login")
            .then().statusCode(405)
            .body("error", equalTo("METODO_NO_PERMITIDO"));
    }
}
