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

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;

/** Tablón: borradores privados, autor del token, publicar/retirar y avisos fijados arriba. */
@QuarkusTest
class TablonTest {

    private static final Set<String> SOCIO = Set.of("news.listar");
    private static final Set<String> REDACTOR = Set.of("news.listar", "news.crear", "news.editar", "news.eliminar");

    @Inject
    JwtService jwtService;

    @Inject
    EntityManager em;

    private Integer local;
    private Integer ana;
    private Integer eva;
    private String nombreEva;

    @BeforeEach
    void preparar() {
        local = given().header("Authorization", "Bearer " + jwtService.generarJwt(1, "god@aljawas.local", null, true, Set.of(), "t"))
            .contentType(ContentType.JSON)
            .body(Map.of("codigo", "TABLON-" + System.nanoTime(), "nombre", "Local tablón"))
            .post("/api/locales").then().statusCode(201).extract().path("data.id");
        nombreEva = "Eva " + System.nanoTime();
        QuarkusTransaction.requiringNew().run(() -> {
            ana = crearUsuario("Ana " + System.nanoTime());
            eva = crearUsuario(nombreEva);
        });
    }

    @Test
    void losBorradoresSoloLosVeQuienRedactaYElAutorEsElDelToken() {
        Map<String, Object> cuerpo = new HashMap<>(Map.of("titulo", "  Limpieza el sábado ", "contenido", "A las 10"));
        cuerpo.put("autorId", ana); // se ignora
        Integer id = como(redactor(eva)).body(cuerpo).post("/api/news").then().statusCode(201)
            .body("data.titulo", equalTo("Limpieza el sábado"))
            .body("data.autorId", equalTo(eva))
            .body("data.autorNombre", equalTo(nombreEva))
            .body("data.publicada", equalTo(false))
            .extract().path("data.id");

        como(socio(ana)).get("/api/news").then().statusCode(200).body("data.id", not(hasItem(id)));
        como(socio(ana)).get("/api/news/" + id).then().statusCode(404);
        como(socio(ana)).get("/api/news/borradores").then().statusCode(403);
        como(redactor(eva)).get("/api/news/borradores").then().statusCode(200).body("data.id", hasItem(id));
        como(redactor(eva)).get("/api/news/" + id).then().statusCode(200);

        como(redactor(eva)).put("/api/news/" + id + "/publish").then().statusCode(200)
            .body("data.fechaPublicacion", notNullValue());
        como(socio(ana)).get("/api/news/" + id).then().statusCode(200);

        como(redactor(eva)).delete("/api/news/" + id + "/publish").then().statusCode(200)
            .body("data.publicada", equalTo(false))
            .body("data.fechaPublicacion", nullValue());
        como(socio(ana)).get("/api/news").then().body("data.id", not(hasItem(id)));
    }

    @Test
    void lasFijadasVanArribaYSeValidaElTexto() {
        Integer antigua = publicar(Map.of("titulo", "Cuota de enero", "contenido", "…", "fijada", true, "publicar", true));
        Integer nueva = publicar(Map.of("titulo", "Fotos de la cena", "contenido", "…", "publicar", true));
        como(socio(ana)).get("/api/news").then().statusCode(200).body("data.id", contains(antigua, nueva));

        como(redactor(eva)).body(Map.of("titulo", "Cuota de enero", "contenido", "…", "fijada", false))
            .put("/api/news/" + antigua).then().statusCode(200).body("data.fijada", equalTo(false));
        como(socio(ana)).get("/api/news").then().body("data.id", contains(nueva, antigua));

        como(redactor(eva)).body(Map.of("titulo", " ", "contenido", "x")).post("/api/news")
            .then().statusCode(400).body("error", equalTo("DATOS_INVALIDOS"));
    }

    private Integer publicar(Map<String, Object> cuerpo) {
        return como(redactor(eva)).body(cuerpo).post("/api/news").then().statusCode(201)
            .body("data.publicada", equalTo(true)).extract().path("data.id");
    }

    private Integer crearUsuario(String nombre) {
        return ((Number) em.createNativeQuery("INSERT INTO usuarios (nombre, email, local_id, es_god, activo, fecha_creacion) "
                + "VALUES (:n, :e, :l, false, true, now()) RETURNING id")
            .setParameter("n", nombre)
            .setParameter("e", nombre.replace(' ', '.').toLowerCase() + "@example.com")
            .setParameter("l", local)
            .getSingleResult()).intValue();
    }

    private String socio(Integer usuario) {
        return jwtService.generarJwt(usuario, "u" + usuario + "@example.com", local, false, SOCIO, "t");
    }

    private String redactor(Integer usuario) {
        return jwtService.generarJwt(usuario, "u" + usuario + "@example.com", local, false, REDACTOR, "t");
    }

    private static RequestSpecification como(String token) {
        return given().header("Authorization", "Bearer " + token).contentType(ContentType.JSON);
    }
}
