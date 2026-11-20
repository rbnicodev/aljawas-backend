package com.aljawas.backend.reservations;

import io.quarkus.test.junit.QuarkusTest;
import jakarta.ws.rs.core.Response;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;
import static org.hamcrest.CoreMatchers.is;

@QuarkusTest
public class ReservaDayResourceTest {
    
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
            .when().get("/api/reservations/day")
            .then()
            .statusCode(200);
    }
    
    @Test
    public void testCrearReservaSinDatos() {
        given()
            .contentType("application/json")
            .body("{}")
            .when().post("/api/reservations/day")
            .then()
            .statusCode(400);
    }
}
