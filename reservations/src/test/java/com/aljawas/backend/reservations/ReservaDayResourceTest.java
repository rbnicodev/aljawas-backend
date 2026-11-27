package com.aljawas.backend.reservations;

import com.aljawas.backend.auth.service.JwtService;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import jakarta.ws.rs.core.Response;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static io.restassured.RestAssured.given;
import static org.hamcrest.CoreMatchers.is;

@QuarkusTest
@QuarkusTestResource(TestJwtKeys.class)
public class ReservaDayResourceTest {

    @Inject
    JwtService jwtService;

    private String tokenGod() {
        return jwtService.generarJwt(1, "god@aljawas.local", null, true, Set.of(), "test-device");
    }

    private String tokenUsuarioLocal(Integer localId) {
        return jwtService.generarJwt(2, "usuario@aljawas.local", localId, false,
                Set.of("reservations.listar", "reservations.crear"), "test-device");
    }
    
    @Test
    public void testHealthEndpoint() {
        given()
            .when().get("/api/reservations/day/health")
            .then()
            .statusCode(200)
            .body("status", is("healthy"));
    }
    
    @Test
    public void testListarReservasVacia() {
        given()
            .header("Authorization", "Bearer " + tokenGod())
            .when().get("/api/reservations/day")
            .then()
            .statusCode(200);
    }
    
    @Test
    public void testCrearReservaSinDatos() {
        given()
            .header("Authorization", "Bearer " + tokenGod())
            .contentType("application/json")
            .body("{}")
            .when().post("/api/reservations/day")
            .then()
            .statusCode(400);
    }

    @Test
    public void testUsuarioLocalPuedeListarSuLocal() {
        given()
            .header("Authorization", "Bearer " + tokenUsuarioLocal(2))
            .when().get("/api/reservations/day/local/2")
            .then()
            .statusCode(200);
    }

    @Test
    public void testUsuarioLocalNoPuedeListarOtroLocal() {
        given()
            .header("Authorization", "Bearer " + tokenUsuarioLocal(2))
            .when().get("/api/reservations/day/local/1")
            .then()
            .statusCode(404);
    }

    @Test
    public void testUsuarioLocalNoPuedeCrearReservaEnOtroLocal() {
        given()
            .header("Authorization", "Bearer " + tokenUsuarioLocal(2))
            .contentType("application/json")
            .body("{\"usuarioId\":1,\"localId\":1,\"fechaReserva\":\"2030-01-01\"}")
            .when().post("/api/reservations/day")
            .then()
            .statusCode(404);
    }
}
