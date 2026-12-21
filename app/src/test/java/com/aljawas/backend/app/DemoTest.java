package com.aljawas.backend.app;

import com.aljawas.backend.app.demo.LimpiezaDemo;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.QuarkusTestProfile;
import io.quarkus.test.junit.TestProfile;
import io.restassured.http.ContentType;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.startsWith;
import static org.junit.jupiter.api.Assertions.assertEquals;

@QuarkusTest
@TestProfile(DemoTest.Demo.class)
class DemoTest {

    public static class Demo implements QuarkusTestProfile {
        @Override
        public Map<String, String> getConfigOverrides() {
            return Map.of("aljawas.demo.activa", "true", "aljawas.demo.cerrar-cuentas-ajenas", "false");
        }
    }

    @Inject
    EntityManager em;

    @Inject
    LimpiezaDemo limpieza;

    private io.restassured.response.ExtractableResponse<?> entrar(String email) {
        return given().contentType(ContentType.JSON)
            .body(Map.of("email", email, "password", "demo", "dispositivo_id", "disp-demo"))
            .post("/api/auth/login").then().statusCode(200).extract();
    }

    @Test
    void elSocioEntraEnSuPropiaDemoConDatos() {
        var socio = entrar("socio@demo");
        String token = socio.path("data.access_token");
        Integer local = socio.path("data.local_id");
        given().auth().oauth2(token).get("/api/auth/me").then().statusCode(200)
            .body("data.nombre", equalTo("Visitante (socio)"));
        given().auth().oauth2(token).get("/api/reservations/day/local/" + local).then().statusCode(200)
            .body("data.size()", greaterThan(4));
        given().auth().oauth2(token).get("/api/news").then().statusCode(200)
            .body("data.titulo", hasItem("Bienvenido a la demo"));
        given().auth().oauth2(token).get("/api/inventario/productos").then().statusCode(200)
            .body("data.size()", equalTo(7));
        // Cuotas de dos meses pagadas; debe la derrama (15) y las dos cervezas que no ha repuesto (2)
        given().auth().oauth2(token).get("/api/tesoreria/mi-cuenta").then().statusCode(200)
            .body("data.saldo", equalTo(17.0f));
        // Un socio no ve los libros
        given().auth().oauth2(token).get("/api/tesoreria/movimientos").then().statusCode(403);

        // Otra entrada es otra demo, con otro local
        Integer otro = entrar("SOCIO@demo ").path("data.local_id");
        org.junit.jupiter.api.Assertions.assertNotEquals(local, otro);
    }

    @Test
    void laJuntaLoVeTodo() {
        String token = entrar("junta@demo").path("data.access_token");
        given().auth().oauth2(token).get("/api/auth/me").then().statusCode(200)
            .body("data.nombre", equalTo("Visitante (junta)"));
        given().auth().oauth2(token).get("/api/tesoreria/movimientos").then().statusCode(200)
            .body("data.size()", greaterThan(10));
        given().auth().oauth2(token).get("/api/tesoreria/socios").then().statusCode(200)
            .body("data.size()", equalTo(10));
        given().auth().oauth2(token).get("/api/reservations/day/pendientes").then().statusCode(200)
            .body("data.size()", equalTo(1));
        given().auth().oauth2(token).get("/api/mesas/turnos/proximos").then().statusCode(200)
            .body("data.size()", equalTo(4));
    }

    @Test
    void conOtraContrasenaNoEntra() {
        given().contentType(ContentType.JSON)
            .body(Map.of("email", "junta@demo", "password", "otra", "dispositivo_id", "disp-demo"))
            .post("/api/auth/login").then().statusCode(401).body("error", equalTo("CREDENCIALES_INCORRECTAS"));
    }

    @Test
    void pasadaLaHoraSeBorraEntera() {
        var junta = entrar("junta@demo");
        Integer local = junta.path("data.local_id");
        String refresh = junta.path("data.refresh_token");
        // Se usa un poco: reserva un día y gasta existencias
        String token = junta.path("data.access_token");
        given().auth().oauth2(token).contentType(ContentType.JSON)
            .body(Map.of("fechaReserva", java.time.LocalDate.now().plusDays(30).toString()))
            .post("/api/reservations/day").then().statusCode(201);

        QuarkusTransaction.requiringNew().run(() -> em.createNativeQuery(
                "UPDATE locales SET creado_en = now() - interval '61 minutes' WHERE id = :l")
            .setParameter("l", local).executeUpdate());
        limpieza.limpiar();

        long quedan = QuarkusTransaction.requiringNew().call(() -> ((Number) em.createNativeQuery("""
                SELECT (SELECT COUNT(*) FROM locales WHERE id = :l) + (SELECT COUNT(*) FROM usuarios WHERE local_id = :l)
                     + (SELECT COUNT(*) FROM movimientos WHERE local_id = :l)""")
            .setParameter("l", local).getSingleResult()).longValue());
        assertEquals(0, quedan);
        // La sesión ya no se puede renovar: la app vuelve al login
        given().contentType(ContentType.JSON)
            .body(Map.of("refresh_token", refresh, "dispositivo_id", "disp-demo"))
            .post("/api/auth/refresh").then().statusCode(not(200));
    }

    @Test
    void lasDemosRecientesNoSeBorran() {
        Integer local = entrar("socio@demo").path("data.local_id");
        limpieza.limpiar();
        String codigo = QuarkusTransaction.requiringNew().call(() -> (String) em.createNativeQuery(
            "SELECT codigo FROM locales WHERE id = :l").setParameter("l", local).getSingleResult());
        org.hamcrest.MatcherAssert.assertThat(codigo, startsWith("DEMO-"));
    }
}
