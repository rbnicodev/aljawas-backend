package com.aljawas.backend.menus;

import com.aljawas.backend.auth.service.JwtService;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static io.restassured.RestAssured.given;

@QuarkusTest
@QuarkusTestResource(TestJwtKeys.class)
class MenusResourceTest {

    @Inject
    JwtService jwtService;

    private String tokenUsuarioLocal(Integer localId) {
        return jwtService.generarJwt(2, "usuario@aljawas.local", localId, false,
                Set.of("menus.listar"), "test-device");
    }

    @Test
    void usuarioLocalPuedeListarMenusDeSuLocal() {
        given()
            .header("Authorization", "Bearer " + tokenUsuarioLocal(2))
            .when().get("/api/menus/local/2")
            .then().statusCode(200);
    }

    @Test
    void usuarioLocalNoPuedeListarMenusDeOtroLocal() {
        given()
            .header("Authorization", "Bearer " + tokenUsuarioLocal(2))
            .when().get("/api/menus/local/1")
            .then().statusCode(404);
    }

    @Test
    void sinTokenDevuelve401() {
        given()
            .when().get("/api/menus/local/2")
            .then().statusCode(401);
    }
}
