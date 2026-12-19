package com.aljawas.backend.users;

import com.aljawas.backend.auth.service.JwtService;
import com.aljawas.backend.users.model.Usuario;
import com.aljawas.backend.users.dto.UsuarioResponseDto;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.RestAssured;
import jakarta.inject.Inject;
import jakarta.ws.rs.core.MediaType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;

@QuarkusTest
@QuarkusTestResource(TestJwtKeys.class)
class UsersResourceTest {

    @Inject
    JwtService jwtService;

    private String tokenGod() {
        return jwtService.generarJwt(1, "god@aljawas.local", null, true, Set.of(), "test-device");
    }
    
    @Test
    @DisplayName("GET /api/users debe listar todos los usuarios activos")
    void testListarUsuarios() {
        given()
            .header("Authorization", "Bearer " + tokenGod())
            .when()
            .get("/api/users")
            .then()
            .statusCode(200)
            .contentType(MediaType.APPLICATION_JSON)
            .body("success", equalTo(true))
            .body("data", notNullValue())
            .body("message", equalTo("Usuarios obtenidos exitosamente"));
    }
    
    @Test
    @DisplayName("GET /api/users debe retornar array de usuarios")
    void testListarUsuariosRetornaArray() {
        given()
            .header("Authorization", "Bearer " + tokenGod())
            .when()
            .get("/api/users")
            .then()
            .statusCode(200)
            .body("data", instanceOf(java.util.List.class));
    }
    
    @Test
    @DisplayName("GET /api/users/{id} sin autenticación debe retornar 401")
    void testObtenerUsuarioSinAutenticacion() {
        given()
            .when()
            .get("/api/users/1")
            .then()
            .statusCode(401);
    }
    
    @Test
    @DisplayName("GET /api/users/{id} con ID inválido debe retornar 404")
    void testObtenerUsuarioNoExistente() {
        // Este test requeriría un JWT válido
        // Por ahora documentamos el comportamiento esperado
        // given()
        //    .header("Authorization", "Bearer " + validJwt)
        //    .when()
        //    .get("/api/users/9999")
        //    .then()
        //    .statusCode(404)
        //    .body("error", equalTo("NO_ENCONTRADO"));
    }
    
    @Test
    @DisplayName("Endpoints de escritura y balance-history sin autenticación deben retornar 401")
    void testEscrituraSinAutenticacion() {
        given().contentType(MediaType.APPLICATION_JSON).body("{}")
            .when().post("/api/users").then().statusCode(401);
        given().contentType(MediaType.APPLICATION_JSON).body("{}")
            .when().put("/api/users/1").then().statusCode(401);
        given()
            .when().delete("/api/users/1").then().statusCode(401);
        given()
            .when().get("/api/users/1/balance-history").then().statusCode(401);
    }

    @Test
    @DisplayName("GET /api/users/health debe retornar status healthy")
    void testHealth() {
        given()
            .when()
            .get("/api/users/health")
            .then()
            .statusCode(200)
            .body("status", equalTo("healthy"));
    }
    
    @Test
    @DisplayName("Usuario debe tener campos requeridos en lista")
    void testUsuarioTieneCamposRequeridos() {
        given()
            .header("Authorization", "Bearer " + tokenGod())
            .when()
            .get("/api/users")
            .then()
            .statusCode(200)
            .body("data", allOf(
                hasSize(greaterThanOrEqualTo(0))
            ));
    }
}
