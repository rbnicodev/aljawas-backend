package com.aljawas.backend.users;

import com.aljawas.backend.auth.service.JwtService;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;

@QuarkusTest
@QuarkusTestResource(TestJwtKeys.class)
class PerfilesResourceTest {

    @Inject
    JwtService jwtService;

    private String tokenAdminLocal(int localId) {
        return jwtService.generarJwt(2, "admin@aljawas.local", localId, false,
            Set.of("admin.usuarios"), "test-device");
    }

    @Test
    @DisplayName("GET /api/perfiles de otro local debe retornar 403")
    void testListarPerfilesDeOtroLocalRechazado() {
        given()
            .header("Authorization", "Bearer " + tokenAdminLocal(1))
            .queryParam("localId", 2)
            .when()
            .get("/api/perfiles")
            .then()
            .statusCode(403)
            .body("error", equalTo("LOCAL_NO_PERMITIDO"));
    }

    @Test
    @DisplayName("GET /api/perfiles sin admin.usuarios debe retornar 403")
    void testListarPerfilesSinPermiso() {
        String token = jwtService.generarJwt(3, "usuario@aljawas.local", 1, false, Set.of(), "test-device");
        given()
            .header("Authorization", "Bearer " + token)
            .when()
            .get("/api/perfiles")
            .then()
            .statusCode(403);
    }
}
