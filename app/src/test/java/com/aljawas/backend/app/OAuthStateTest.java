package com.aljawas.backend.app;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.notNullValue;

@QuarkusTest
class OAuthStateTest {

    @Test
    void soloSeOfrecenLosProveedoresConCredenciales() {
        // Facebook y Apple no tienen credenciales en los tests (Google puede tenerlas en un .env local)
        given().when().get("/api/auth/oauth/proveedores")
            .then().statusCode(200)
            .body("data", org.hamcrest.Matchers.not(org.hamcrest.Matchers.hasItem("facebook")))
            .body("data", org.hamcrest.Matchers.not(org.hamcrest.Matchers.hasItem("apple")));
    }

    @Test
    void elLoginExigeDispositivo() {
        given().when().get("/api/auth/oauth/google/login").then().statusCode(400);
    }

    @Test
    void elLoginDevuelveUnStateQueVaEnLaUrl() {
        String state = given().queryParam("dispositivo_id", "disp-1")
            .when().get("/api/auth/oauth/google/login")
            .then().statusCode(200).body("data.state", notNullValue())
            .extract().path("data.state");

        given().queryParam("dispositivo_id", "disp-1")
            .when().get("/api/auth/oauth/facebook/login")
            .then().statusCode(200).body("data.login_url", containsString("state="));
        org.junit.jupiter.api.Assertions.assertFalse(state.isBlank());
    }

    @Test
    void unCallbackSinStateEmitidoSeRechazaSinLlamarAlProveedor() {
        given().contentType(ContentType.JSON)
            .body("{\"code\":\"x\",\"state\":\"inventado\",\"dispositivo_id\":\"disp-1\"}")
            .when().post("/api/auth/oauth/google/callback")
            .then().statusCode(400);
    }

    @Test
    void unStateDeOtroDispositivoSeRechaza() {
        String state = given().queryParam("dispositivo_id", "disp-atacante")
            .when().get("/api/auth/oauth/apple/login")
            .then().statusCode(200).extract().path("data.state");

        given().contentType(ContentType.JSON)
            .body("{\"code\":\"x\",\"state\":\"" + state + "\",\"dispositivo_id\":\"disp-victima\"}")
            .when().post("/api/auth/oauth/apple/callback")
            .then().statusCode(400);
    }

    @Test
    void conStateValidoSePasaAlProveedor() {
        String state = given().queryParam("dispositivo_id", "disp-ok")
            .when().get("/api/auth/oauth/google/login")
            .then().statusCode(200).extract().path("data.state");

        // Sin credenciales de Google en tests el intercambio del code falla: 401, no 400 de state
        given().contentType(ContentType.JSON)
            .body("{\"code\":\"x\",\"state\":\"" + state + "\",\"dispositivo_id\":\"disp-ok\"}")
            .when().post("/api/auth/oauth/google/callback")
            .then().statusCode(401);
    }
}
