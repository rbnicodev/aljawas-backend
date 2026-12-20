package com.aljawas.backend.app;

import com.aljawas.backend.auth.service.JwtService;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;
import jakarta.inject.Inject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;

/** Libro de socios: número correlativo, DNI comprobado, bajas con fecha y readmisión. */
@QuarkusTest
class SociosTest {

    private static final Set<String> JUNTA = Set.of("users.listar", "users.crear", "users.editar", "users.eliminar",
        "admin.usuarios");

    @Inject
    JwtService jwtService;

    private Integer local;
    private Integer perfil;

    @BeforeEach
    void preparar() {
        local = como(god()).body(Map.of("codigo", "SOC-" + System.nanoTime(), "nombre", "Local socios"))
            .post("/api/locales").then().statusCode(201).extract().path("data.id");
        perfil = como(god()).get("/api/perfiles?localId=" + local).then().statusCode(200)
            .extract().path("data.find { it.nombre == 'Usuario Estándar' }.id");
    }

    @Test
    void altaConDatosDeSocioYNumeroCorrelativo() {
        String sufijo = String.valueOf(System.nanoTime());
        Integer primero = alta(Map.of("nombre", "Pepe García", "email", "pepe" + sufijo + "@example.com",
                "dni", "12345678-z", "telefono", " 600 111 222 ", "localidad", "Alcoy", "fechaNacimiento", "1970-05-02"))
            .then().statusCode(201)
            .body("data.numeroSocio", equalTo(1))
            .body("data.dni", equalTo("12345678Z"))
            .body("data.telefono", equalTo("600 111 222"))
            .body("data.perfilNombre", equalTo("Usuario Estándar"))
            .body("data.fechaAlta", equalTo(LocalDate.now().toString()))
            .body("data.accesoPendiente", equalTo(true))
            .extract().path("data.id");
        // Mismo nombre que otro socio: se permite; se entra con el email
        alta(Map.of("nombre", "Pepe García", "email", "pepe2" + sufijo + "@example.com", "dni", "X1234567L"))
            .then().statusCode(201).body("data.numeroSocio", equalTo(2));

        alta(Map.of("nombre", "Ana", "email", "ana" + sufijo + "@example.com", "dni", "12345678A"))
            .then().statusCode(400).body("error", equalTo("DNI_INVALIDO"));
        alta(Map.of("nombre", "Ana", "email", "ana" + sufijo + "@example.com", "numeroSocio", 2))
            .then().statusCode(409).body("error", equalTo("NUMERO_SOCIO_DUPLICADO"));
        alta(Map.of("nombre", "Ana", "email", "PEPE" + sufijo + "@example.com"))
            .then().statusCode(409).body("error", equalTo("USUARIO_DUPLICADO"));

        como(junta()).body(Map.of("telefono", "", "direccion", "C/ Mayor 1")).put("/api/users/" + primero)
            .then().statusCode(200).body("data.telefono", nullValue()).body("data.direccion", equalTo("C/ Mayor 1"));
        como(junta()).post("/api/users/" + primero + "/enlace-acceso").then().statusCode(204);
    }

    @Test
    void laBajaGuardaLaFechaYSePuedeReadmitir() {
        Integer socio = alta(Map.of("nombre", "Luis", "email", "luis" + System.nanoTime() + "@example.com"))
            .then().statusCode(201).extract().path("data.id");

        como(junta()).delete("/api/users/" + socio).then().statusCode(200);
        como(junta()).get("/api/users").then().body("data.id", not(hasItem(socio)));
        como(junta()).get("/api/users?bajas=true").then().statusCode(200).body("data.id", hasItem(socio));
        como(junta()).get("/api/users/" + socio).then().statusCode(200)
            .body("data.activo", equalTo(false))
            .body("data.fechaBaja", equalTo(LocalDate.now().toString()));
        como(junta()).post("/api/users/" + socio + "/enlace-acceso").then().statusCode(409);

        como(junta()).body(Map.of("activo", true)).put("/api/users/" + socio).then().statusCode(200)
            .body("data.activo", equalTo(true)).body("data.fechaBaja", nullValue());

        // Un socio normal no ve a los demás ni las bajas
        String normal = jwtService.generarJwt(socio, "luis@example.com", local, false, Set.of("users.listar"), "t");
        como(normal).get("/api/users?bajas=true").then().statusCode(200).body("data.size()", equalTo(0));
        como(normal).get("/api/users").then().body("data.size()", equalTo(1)).body("data[0].fechaAlta", notNullValue());
    }

    @Test
    void cadaSocioEditaSusDatosPeroNoElEmailNiElNumero() {
        String email = "maria" + System.nanoTime() + "@example.com";
        Integer socio = alta(Map.of("nombre", "María", "email", email)).then().statusCode(201).extract().path("data.id");
        // Sin ningún permiso: le basta con haber iniciado sesión
        String propio = jwtService.generarJwt(socio, email, local, false, Set.of(), "t");

        como(propio).get("/api/users/me").then().statusCode(200)
            .body("data.id", equalTo(socio)).body("data.numeroSocio", equalTo(1));
        como(propio).body(Map.of("nombre", " María López ", "telefono", "600 000 000", "dni", "12345678z",
                "localidad", "Alcoy", "fechaNacimiento", "1980-01-31",
                "email", "otro@example.com", "numeroSocio", 99, "perfilId", 12345, "fechaAlta", "2000-01-01"))
            .put("/api/users/me").then().statusCode(200)
            .body("data.nombre", equalTo("María López"))
            .body("data.dni", equalTo("12345678Z"))
            .body("data.localidad", equalTo("Alcoy"))
            .body("data.fechaNacimiento", equalTo("1980-01-31"))
            .body("data.email", equalTo(email))
            .body("data.numeroSocio", equalTo(1))
            .body("data.perfilId", equalTo(perfil))
            .body("data.fechaAlta", equalTo(LocalDate.now().toString()));

        como(propio).body(Map.of("dni", "12345678A")).put("/api/users/me")
            .then().statusCode(400).body("error", equalTo("DNI_INVALIDO"));
        como(propio).body(Map.of("telefono", "")).put("/api/users/me")
            .then().statusCode(200).body("data.telefono", nullValue()).body("data.localidad", equalTo("Alcoy"));
        given().contentType(ContentType.JSON).get("/api/users/me").then().statusCode(401);
    }

    private io.restassured.response.Response alta(Map<String, Object> datos) {
        Map<String, Object> cuerpo = new HashMap<>(datos);
        cuerpo.put("perfilId", perfil);
        return como(junta()).body(cuerpo).post("/api/users");
    }

    private String god() {
        return jwtService.generarJwt(1, "god@aljawas.local", null, true, Set.of(), "t");
    }

    private String junta() {
        return jwtService.generarJwt(999_999, "junta@example.com", local, false, JUNTA, "t");
    }

    private static RequestSpecification como(String token) {
        return given().header("Authorization", "Bearer " + token).contentType(ContentType.JSON);
    }
}
