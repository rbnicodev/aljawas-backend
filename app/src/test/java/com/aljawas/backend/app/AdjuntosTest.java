package com.aljawas.backend.app;

import com.aljawas.backend.auth.service.JwtService;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Map;
import java.util.Set;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;

/** Justificantes: tipo deducido del contenido, quién puede verlos y ligarlos a un gasto. */
@QuarkusTest
class AdjuntosTest {

    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0x10, 'J', 'F', 'I', 'F', 0};

    @Inject
    JwtService jwtService;

    @Inject
    EntityManager em;

    private Integer local;
    private Integer ana;
    private Integer luis;

    @BeforeEach
    void preparar() {
        local = given().header("Authorization", "Bearer " + jwtService.generarJwt(1, "god@aljawas.local", null, true, Set.of(), "t"))
            .contentType(ContentType.JSON).body(Map.of("codigo", "ADJ-" + System.nanoTime(), "nombre", "Local adjuntos"))
            .post("/api/locales").then().statusCode(201).extract().path("data.id");
        String sufijo = String.valueOf(System.nanoTime());
        QuarkusTransaction.requiringNew().run(() -> {
            ana = crearUsuario("Ana " + sufijo);
            luis = crearUsuario("Luis " + sufijo);
        });
    }

    @Test
    void elTicketSoloLoVenQuienLoSubeYElTesorero() {
        Integer ticket = subir(token(ana, Set.of()), JPEG, "ticket.png").then().statusCode(201)
            .body("data.tipoMime", equalTo("image/jpeg"))
            .body("data.tamano", equalTo(JPEG.length))
            .extract().path("data.id");

        byte[] descargado = given().header("Authorization", "Bearer " + token(ana, Set.of()))
            .get("/api/adjuntos/" + ticket).then().statusCode(200)
            .header("Content-Type", equalTo("image/jpeg")).extract().asByteArray();
        assertArrayEquals(JPEG, descargado);
        given().header("Authorization", "Bearer " + token(luis, Set.of())).get("/api/adjuntos/" + ticket)
            .then().statusCode(404);
        given().header("Authorization", "Bearer " + token(luis, Set.of("payments.listar"))).get("/api/adjuntos/" + ticket)
            .then().statusCode(200);

        // Luis no puede usar el ticket de Ana; Ana sí
        Map<String, Object> gasto = Map.of("fecha", LocalDate.now().toString(), "concepto", "Bombillas", "importe", 5,
            "adjuntoId", ticket);
        como(token(luis, Set.of())).body(gasto).post("/api/tesoreria/mi-cuenta/gastos").then().statusCode(404);
        como(token(ana, Set.of())).body(gasto).post("/api/tesoreria/mi-cuenta/gastos").then().statusCode(201)
            .body("data.adjuntoId", equalTo(ticket));
    }

    @Test
    void seRechazaLoQueNoEsFotoNiPdf() {
        subir(token(ana, Set.of()), "<html>hola</html>".getBytes(StandardCharsets.UTF_8), "foto.jpg")
            .then().statusCode(415).body("error", equalTo("TIPO_NO_PERMITIDO"));
        subir(token(ana, Set.of()), "%PDF-1.4".getBytes(StandardCharsets.US_ASCII), "factura.pdf")
            .then().statusCode(201).body("data.tipoMime", equalTo("application/pdf"));
        given().header("Authorization", "Bearer " + token(ana, Set.of()))
            .multiPart("archivo", "foto.jpg", JPEG, "image/jpeg").multiPart("ambito", "TABLON")
            .post("/api/adjuntos").then().statusCode(403);
    }

    private io.restassured.response.Response subir(String token, byte[] contenido, String nombre) {
        return given().header("Authorization", "Bearer " + token)
            .multiPart("archivo", nombre, contenido, "application/octet-stream")
            .post("/api/adjuntos");
    }

    private Integer crearUsuario(String nombre) {
        return ((Number) em.createNativeQuery("INSERT INTO usuarios (nombre, email, local_id, es_god, activo, fecha_creacion) "
                + "VALUES (:n, :e, :l, false, true, now()) RETURNING id")
            .setParameter("n", nombre)
            .setParameter("e", nombre.replace(' ', '.').toLowerCase() + "@example.com")
            .setParameter("l", local)
            .getSingleResult()).intValue();
    }

    private String token(Integer usuario, Set<String> permisos) {
        return jwtService.generarJwt(usuario, "u" + usuario + "@example.com", local, false, permisos, "t");
    }

    private static RequestSpecification como(String token) {
        return given().header("Authorization", "Bearer " + token).contentType(ContentType.JSON);
    }
}
