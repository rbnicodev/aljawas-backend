package com.aljawas.backend.app;

import com.aljawas.backend.adjuntos.service.AdjuntosService;
import com.aljawas.backend.auth.service.JwtService;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Fotos en las noticias del tablón y limpieza de los archivos que nadie usa. */
@QuarkusTest
class FotosTablonTest {

    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0x10, 'J', 'F', 'I', 'F', 0};
    private static final byte[] PDF = "%PDF-1.4 hola".getBytes();
    private static final Set<String> SOCIO = Set.of("news.listar");
    private static final Set<String> REDACTOR = Set.of("news.listar", "news.crear", "news.editar", "news.eliminar");

    @Inject
    JwtService jwtService;

    @Inject
    EntityManager em;

    @Inject
    AdjuntosService adjuntos;

    private Integer local;
    private Integer otroLocal;
    private Integer eva;
    private Integer ana;

    @BeforeEach
    void preparar() {
        local = crearLocal();
        otroLocal = crearLocal();
        QuarkusTransaction.requiringNew().run(() -> {
            eva = crearUsuario("Eva " + System.nanoTime(), local);
            ana = crearUsuario("Ana " + System.nanoTime(), local);
        });
    }

    @Test
    void unaNoticiaLlevaFotosEnOrdenYTodoElLocalLasVe() {
        Integer foto1 = subirFoto(redactor(), JPEG, "cena.jpg");
        Integer foto2 = subirFoto(redactor(), JPEG, "paella.jpg");

        Integer id = como(redactor()).body(noticia(List.of(foto2, foto1, foto2), true)).post("/api/news")
            .then().statusCode(201)
            .body("data.imagenes", contains(foto2, foto1))
            .extract().path("data.id");

        como(socio()).get("/api/news").then().statusCode(200)
            .body("data.find { it.id == " + id + " }.imagenes", contains(foto2, foto1));
        given().header("Authorization", "Bearer " + socio()).get("/api/adjuntos/" + foto1).then().statusCode(200);

        // Editar sin mandar imagenes las deja; mandar una lista las sustituye
        como(redactor()).body(noticia(null, false)).put("/api/news/" + id).then().statusCode(200)
            .body("data.imagenes", contains(foto2, foto1));
        como(redactor()).body(noticia(List.of(foto1), false)).put("/api/news/" + id).then().statusCode(200)
            .body("data.imagenes", contains(foto1));
        como(redactor()).body(noticia(List.of(), false)).put("/api/news/" + id).then().statusCode(200)
            .body("data.imagenes", empty());
    }

    @Test
    void soloFotosDelTablonDelMismoLocal() {
        Integer ticket = given().header("Authorization", "Bearer " + redactor())
            .multiPart("archivo", "ticket.jpg", JPEG, "application/octet-stream")
            .post("/api/adjuntos").then().statusCode(201).extract().path("data.id"); // ámbito TESORERIA
        Integer pdf = subirFoto(redactor(), PDF, "acta.pdf");
        Integer ajena = subirFoto(jwtService.generarJwt(eva, "eva@example.com", otroLocal, false, REDACTOR, "t"),
            JPEG, "otra.jpg");

        for (Integer mala : List.of(ticket, pdf, ajena, 999_999)) {
            como(redactor()).body(noticia(List.of(mala), true)).post("/api/news").then().statusCode(400)
                .body("error", equalTo("IMAGEN_INVALIDA"));
        }
        List<Integer> once = java.util.stream.Stream.generate(() -> subirFoto(redactor(), JPEG, "f.jpg")).limit(11).toList();
        como(redactor()).body(noticia(once, true)).post("/api/news").then().statusCode(400)
            .body("error", equalTo("DEMASIADAS_IMAGENES"));
    }

    @Test
    void laLimpiezaBorraSoloLoQueNadieUsa() {
        Integer usada = subirFoto(redactor(), JPEG, "usada.jpg");
        Integer suelta = subirFoto(redactor(), JPEG, "suelta.jpg");
        como(redactor()).body(noticia(List.of(usada), true)).post("/api/news").then().statusCode(201);

        // Recién subidas: el margen las protege
        List<String> rutas = adjuntos.quitarHuerfanos(Duration.ofDays(2));
        assertFalse(rutas.stream().anyMatch(r -> r.startsWith(local + "/")));

        QuarkusTransaction.requiringNew().run(() -> em.createNativeQuery(
                "UPDATE adjuntos SET fecha_creacion = now() - interval '3 days' WHERE local_id = :l")
            .setParameter("l", local).executeUpdate());
        rutas = adjuntos.quitarHuerfanos(Duration.ofDays(2));
        assertTrue(rutas.stream().filter(r -> r.startsWith(local + "/")).count() == 1, rutas.toString());
        assertTrue(adjuntos.borrarArchivos(rutas) >= 1);

        given().header("Authorization", "Bearer " + socio()).get("/api/adjuntos/" + suelta).then().statusCode(404);
        given().header("Authorization", "Bearer " + socio()).get("/api/adjuntos/" + usada).then().statusCode(200);
    }

    // ========== AUXILIARES ==========

    private static Map<String, Object> noticia(List<Integer> imagenes, boolean publicar) {
        Map<String, Object> cuerpo = new HashMap<>(Map.of("titulo", "Cena de hermandad", "contenido", "Qué noche",
            "publicar", publicar));
        if (imagenes != null) {
            cuerpo.put("imagenes", imagenes);
        }
        return cuerpo;
    }

    private Integer subirFoto(String token, byte[] contenido, String nombre) {
        return given().header("Authorization", "Bearer " + token)
            .multiPart("archivo", nombre, contenido, "application/octet-stream")
            .multiPart("ambito", "TABLON")
            .post("/api/adjuntos").then().statusCode(201).extract().path("data.id");
    }

    private Integer crearLocal() {
        return given().header("Authorization", "Bearer " + jwtService.generarJwt(1, "god@aljawas.local", null, true, Set.of(), "t"))
            .contentType(ContentType.JSON).body(Map.of("codigo", "FOT-" + System.nanoTime(), "nombre", "Local fotos"))
            .post("/api/locales").then().statusCode(201).extract().path("data.id");
    }

    private Integer crearUsuario(String nombre, Integer localId) {
        return ((Number) em.createNativeQuery("INSERT INTO usuarios (nombre, email, local_id, es_god, activo, fecha_creacion) "
                + "VALUES (:n, :e, :l, false, true, now()) RETURNING id")
            .setParameter("n", nombre)
            .setParameter("e", nombre.replace(' ', '.').toLowerCase() + "@example.com")
            .setParameter("l", localId)
            .getSingleResult()).intValue();
    }

    private String redactor() {
        return jwtService.generarJwt(eva, "eva@example.com", local, false, REDACTOR, "t");
    }

    private String socio() {
        return jwtService.generarJwt(ana, "ana@example.com", local, false, SOCIO, "t");
    }

    private static RequestSpecification como(String token) {
        return given().header("Authorization", "Bearer " + token).contentType(ContentType.JSON);
    }
}
