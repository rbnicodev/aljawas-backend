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
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;

/** El administrador del local edita los datos de la asociación y compone perfiles con funciones. */
@QuarkusTest
class AjustesLocalTest {

    private static final Set<String> ADMIN = Set.of("admin.parametros", "admin.perfiles", "admin.usuarios",
        "users.crear", "users.listar", "users.eliminar");

    @Inject
    JwtService jwtService;

    private Integer local;

    @BeforeEach
    void preparar() {
        local = como(god()).body(Map.of("codigo", "AJ-" + System.nanoTime(), "nombre", "Local ajustes", "moneda", "EUR"))
            .post("/api/locales").then().statusCode(201).extract().path("data.id");
    }

    @Test
    void elAdministradorEditaLosDatosDeSuAsociacion() {
        como(admin(1)).body(Map.of("nombre", "Penya L'Aljawas", "nif", "g-12345678", "numeroRegistro", "CV-01-012345-A",
                "fechaConstitucion", "2001-06-15", "email", "junta@aljawas.local", "direccion", ""))
            .put("/api/locales/mio").then().statusCode(200)
            .body("data.nombre", equalTo("Penya L'Aljawas"))
            .body("data.nif", equalTo("G12345678"))
            .body("data.direccion", nullValue())
            .body("data.moneda", equalTo("EUR"));
        como(admin(1)).get("/api/locales/mio").then().statusCode(200).body("data.numeroRegistro", equalTo("CV-01-012345-A"));

        como(admin(1)).body(Map.of("nombre", "")).put("/api/locales/mio").then().statusCode(400);
        como(admin(1)).body(Map.of("nombre", "X", "email", "no-es-email")).put("/api/locales/mio")
            .then().statusCode(400).body("error", equalTo("EMAIL_INVALIDO"));
        String socio = jwtService.generarJwt(2, "s@example.com", local, false, Set.of("users.listar"), "t");
        como(socio).get("/api/locales/mio").then().statusCode(403);
    }

    @Test
    void perfilesCompuestosPorFunciones() {
        Integer presidente = como(admin(1)).body(Map.of("nombre", "Presidente", "funciones", List.of("tesorero", "noticias")))
            .post("/api/perfiles").then().statusCode(201)
            .body("data.funciones", containsInAnyOrder("usuario", "tesorero", "noticias"))
            .body("data.permisos", hasItem("payments.procesar"))
            .body("data.esSistema", equalTo(false))
            .extract().path("data.id");
        como(admin(1)).body(Map.of("nombre", "presidente", "funciones", List.of("usuario"))).post("/api/perfiles")
            .then().statusCode(409).body("error", equalTo("PERFIL_DUPLICADO"));
        como(admin(1)).body(Map.of("nombre", "Raro", "funciones", List.of("god"))).post("/api/perfiles")
            .then().statusCode(400).body("error", equalTo("FUNCION_INVALIDA"));

        como(admin(1)).body(Map.of("funciones", List.of("noticias"))).put("/api/perfiles/" + presidente)
            .then().statusCode(200).body("data.permisos", not(hasItem("payments.procesar")));

        // Un socio con el perfil impide borrarlo
        Integer socio = como(admin(1)).body(Map.of("nombre", "Pres", "email", "pres" + System.nanoTime() + "@example.com",
            "perfilId", presidente)).post("/api/users").then().statusCode(201).extract().path("data.id");
        como(admin(1)).delete("/api/perfiles/" + presidente).then().statusCode(409).body("error", equalTo("PERFIL_EN_USO"));
        como(admin(1)).delete("/api/users/" + socio).then().statusCode(200);
        como(admin(1)).delete("/api/perfiles/" + presidente).then().statusCode(200);

        Integer estandar = idDe("Usuario Estándar");
        como(admin(1)).delete("/api/perfiles/" + estandar).then().statusCode(409).body("error", equalTo("PERFIL_DE_SISTEMA"));
    }

    @Test
    void nadieSeQuitaLaAdministracionASiMismo() {
        Integer adminPerfil = idDe("Administrador Local");
        Integer yo = como(admin(1)).body(Map.of("nombre", "Admin", "email", "adm" + System.nanoTime() + "@example.com",
            "perfilId", adminPerfil, "localId", local)).post("/api/users").then().statusCode(201).extract().path("data.id");
        como(admin(yo)).body(Map.of("funciones", List.of("usuario"))).put("/api/perfiles/" + adminPerfil)
            .then().statusCode(409).body("error", equalTo("AUTO_BLOQUEO"));
        como(admin(yo)).body(Map.of("descripcion", "La junta")).put("/api/perfiles/" + adminPerfil)
            .then().statusCode(200).body("data.funciones", contains("administrador"));
    }

    private Integer idDe(String nombre) {
        return como(admin(1)).get("/api/perfiles").then().statusCode(200)
            .extract().path("data.find { it.nombre == '" + nombre + "' }.id");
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
