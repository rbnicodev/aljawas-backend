package com.aljawas.backend.app;

import com.aljawas.backend.auth.service.JwtService;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;
import jakarta.inject.Inject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.not;

/** La junta edita los permisos de los roles del local con capacidades y crea roles propios para los perfiles. */
@QuarkusTest
class RolesTest {

    private static final Set<String> ADMIN = Set.of("admin.parametros", "admin.perfiles", "admin.usuarios",
        "users.crear", "users.listar", "users.eliminar");

    @Inject
    JwtService jwtService;

    private Integer local;

    @BeforeEach
    void preparar() {
        local = como(god()).body(Map.of("codigo", "RO-" + System.nanoTime(), "nombre", "Local roles", "moneda", "EUR"))
            .post("/api/locales").then().statusCode(201).extract().path("data.id");
    }

    @Test
    void losRolesDeSerieSeVenConSusCapacidades() {
        como(admin(1)).get("/api/roles").then().statusCode(200)
            .body("data.find { it.nombre == 'usuario' }.titulo", equalTo("Socio"))
            .body("data.find { it.nombre == 'usuario' }.porDefecto", equalTo(true))
            .body("data.find { it.nombre == 'usuario' }.capacidades", hasItems("reservas.reservar", "tablon.leer"))
            .body("data.find { it.nombre == 'usuario' }.capacidades", not(hasItem("reservas.aprobar")))
            .body("data.find { it.nombre == 'administrador' }.capacidades", hasItems("reservas.aprobar", "local.perfiles"));
        como(admin(1)).get("/api/roles/capacidades").then().statusCode(200)
            .body("data.find { it.clave == 'reservas.aprobar' }.permisos", hasItem("reservations.aprobar"));
        String socio = jwtService.generarJwt(2, "s@example.com", local, false, Set.of("users.listar"), "t");
        como(socio).get("/api/roles").then().statusCode(403);
    }

    @Test
    void unRolPropioSeCreaSeUsaEnUnPerfilYSeBorra() {
        Integer rol = como(admin(1)).body(Map.of("nombre", "Reservas", "descripcion", "Aprueba reservas",
                "capacidades", List.of("reservas.aprobar")))
            .post("/api/roles").then().statusCode(201)
            .body("data.porDefecto", equalTo(false))
            .body("data.permisos", hasItems("reservations.aprobar", "auth.login"))
            .extract().path("data.id");
        como(admin(1)).body(Map.of("nombre", "reservas")).post("/api/roles").then().statusCode(409)
            .body("error", equalTo("ROL_DUPLICADO"));
        como(admin(1)).body(Map.of("nombre", "Socio")).post("/api/roles").then().statusCode(409);
        como(admin(1)).body(Map.of("nombre", "Raro", "capacidades", List.of("todo"))).post("/api/roles")
            .then().statusCode(400).body("error", equalTo("CAPACIDAD_INVALIDA"));

        Integer perfil = como(admin(1)).body(Map.of("nombre", "Junta reservas", "funciones", List.of("Reservas")))
            .post("/api/perfiles").then().statusCode(201)
            .body("data.funciones", containsInAnyOrder("usuario", "Reservas"))
            .body("data.permisos", hasItem("reservations.aprobar"))
            .extract().path("data.id");

        como(admin(1)).body(Map.of("capacidades", List.of("reservas.aprobar", "tablon.publicar")))
            .put("/api/roles/" + rol).then().statusCode(200).body("data.capacidades", hasItem("tablon.publicar"));
        como(admin(1)).get("/api/perfiles").then().statusCode(200)
            .body("data.find { it.id == " + perfil + " }.permisos", hasItem("news.crear"));

        como(admin(1)).delete("/api/roles/" + rol).then().statusCode(409).body("error", equalTo("ROL_EN_USO"));
        como(admin(1)).delete("/api/perfiles/" + perfil).then().statusCode(200);
        como(admin(1)).delete("/api/roles/" + rol).then().statusCode(200);

        Integer usuario = como(admin(1)).get("/api/roles").then().extract().path("data.find { it.nombre == 'usuario' }.id");
        como(admin(1)).delete("/api/roles/" + usuario).then().statusCode(409).body("error", equalTo("ROL_POR_DEFECTO"));
    }

    @Test
    void editarUnRolDeSerieCambiaLosPermisosDeSusPerfiles() {
        Integer usuario = como(admin(1)).get("/api/roles").then().extract().path("data.find { it.nombre == 'usuario' }.id");
        como(admin(1)).body(Map.of("nombre", "Otro", "capacidades", List.of("reservas.ver", "tablon.leer")))
            .put("/api/roles/" + usuario).then().statusCode(200)
            .body("data.nombre", equalTo("usuario"))
            .body("data.permisos", not(hasItem("reservations.crear")))
            .body("data.permisos", hasItem("reservations.listar"));
    }

    @Test
    void nadieSeQuitaLaGestionDeRolesASiMismo() {
        Integer adminPerfil = como(admin(1)).get("/api/perfiles").then()
            .extract().path("data.find { it.nombre == 'Administrador Local' }.id");
        Integer yo = como(admin(1)).body(Map.of("nombre", "Admin", "email", "adm" + System.nanoTime() + "@example.com",
            "perfilId", adminPerfil, "localId", local)).post("/api/users").then().statusCode(201).extract().path("data.id");
        Integer administrador = como(admin(yo)).get("/api/roles").then()
            .extract().path("data.find { it.nombre == 'administrador' }.id");
        como(admin(yo)).body(Map.of("capacidades", List.of("socios.gestionar", "local.ajustes")))
            .put("/api/roles/" + administrador).then().statusCode(409).body("error", equalTo("AUTO_BLOQUEO"));
        como(admin(yo)).get("/api/roles").then()
            .body("data.find { it.nombre == 'administrador' }.capacidades", hasItem("local.perfiles"));
    }

    private String god() {
        return jwtService.generarJwt(1, "god@aljawas.local", null, true, Set.of(), "t");
    }

    private String admin(Integer usuarioId) {
        return jwtService.generarJwt(usuarioId, "admin@example.com", local, false, ADMIN, "t");
    }

    private static RequestSpecification como(String token) {
        return given().header("Authorization", "Bearer " + token).contentType(ContentType.JSON);
    }
}
