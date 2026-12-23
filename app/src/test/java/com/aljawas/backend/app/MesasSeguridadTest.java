package com.aljawas.backend.app;

import com.aljawas.backend.auth.service.JwtService;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;
import jakarta.inject.Inject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Map;
import java.util.Set;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;

/**
 * Permisos (@Secure) y aislamiento por local en los endpoints de mesas.
 * Los datos del local ajeno se crean por HTTP con su gestor; el usuario de prueba es de otro local.
 */
@QuarkusTest
class MesasSeguridadTest {

    @Inject
    JwtService jwtService;

    private Integer localPropio;
    private Integer localAjeno;
    private Integer programaAjeno;
    private Integer turnoAjeno;
    private Integer platoAjeno;

    @BeforeEach
    void preparar() {
        localPropio = crearLocal();
        localAjeno = crearLocal();
        como(gestorAjeno()).contentType(ContentType.JSON)
            .body(Map.of("nombre", "Sábado comida", "orden", 1, "diasDesdeInicio", 0, "horaInicio", "14:00:00"))
            .post("/api/mesas/plantillas?localId=" + localAjeno).then().statusCode(201);
        programaAjeno = como(gestorAjeno()).contentType(ContentType.JSON)
            .body(Map.of("nombre", "Fiestas", "fechaInicio", LocalDate.now().plusDays(30).toString()))
            .post("/api/mesas/programas?localId=" + localAjeno).then().statusCode(201)
            .extract().path("data.id");
        turnoAjeno = como(gestorAjeno()).get("/api/mesas/programas/" + programaAjeno + "/turnos")
            .then().statusCode(200).extract().path("data[0].id");
        platoAjeno = como(gestorAjeno()).contentType(ContentType.JSON)
            .body(Map.of("tipo", "principal", "nombre", "Paella"))
            .post("/api/mesas/turnos/" + turnoAjeno + "/menu/platos").then().statusCode(201)
            .extract().path("data.id");
    }

    @Test
    void sinElPermisoRequeridoResponde403() {
        como(usuario()).get("/api/mesas/plantillas")
            .then().statusCode(403).body("error", equalTo("SIN_PERMISOS"));
        como(usuario("mesas.listar")).put("/api/mesas/parametros")
            .then().statusCode(403).body("error", equalTo("SIN_PERMISOS"));
        como(usuario("mesas.listar", "mesas.reservar")).get("/api/mesas/turnos/" + turnoAjeno + "/reservas")
            .then().statusCode(403).body("error", equalTo("SIN_PERMISOS"));
    }

    @Test
    void conElPermisoAccedeASuLocal() {
        como(usuario("mesas.listar")).get("/api/mesas/plantillas")
            .then().statusCode(200).body("success", equalTo(true));
        como(usuario("mesas.reservar")).get("/api/mesas/reservas/mias")
            .then().statusCode(200);
    }

    @Test
    void losRecursosDeOtroLocalRespondenComoInexistentes() {
        String lector = usuario("mesas.listar");
        como(lector).get("/api/mesas/plantillas?localId=" + localAjeno).then().statusCode(404);
        como(lector).get("/api/mesas/programas/" + programaAjeno + "/turnos").then().statusCode(404);
        como(lector).get("/api/mesas/turnos/" + turnoAjeno + "/menu").then().statusCode(404);
        como(lector).get("/api/mesas/turnos/" + turnoAjeno + "/disponibilidad").then().statusCode(404);

        como(usuario("mesas.gestionar")).get("/api/mesas/turnos/" + turnoAjeno + "/reservas")
            .then().statusCode(404).body("error", equalTo("NO_ENCONTRADO"));
        como(usuario("menus.editar")).contentType(ContentType.JSON)
            .body(Map.of("tipo", "principal", "nombre", "Fideuá"))
            .put("/api/mesas/platos/" + platoAjeno).then().statusCode(404);
        como(usuario("menus.eliminar")).delete("/api/mesas/platos/" + platoAjeno).then().statusCode(404);
    }

    private Integer crearLocal() {
        return como(god()).contentType(ContentType.JSON)
            .body(Map.of("codigo", "MESAS-" + System.nanoTime(), "nombre", "Local de mesas"))
            .post("/api/locales").then().statusCode(201).extract().path("data.id");
    }

    private String god() {
        return jwtService.generarJwt(1, "god@aljawas.local", null, true, Set.of(), "test-device");
    }

    private String gestorAjeno() {
        return jwtService.generarJwt(900002, "gestor@aljawas.local", localAjeno, false, Set.of("mesas.listar", "mesas.gestionar", "menus.listar",
            "menus.crear", "menus.editar", "menus.eliminar"), "test-device");
    }

    private String usuario(String... permisos) {
        return jwtService.generarJwt(900001, "mesas@aljawas.local", localPropio, false, Set.of(permisos), "test-device");
    }

    private static RequestSpecification como(String token) {
        return given().header("Authorization", "Bearer " + token);
    }
}
