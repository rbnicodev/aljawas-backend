package com.aljawas.backend.app;

import com.aljawas.backend.auth.service.JwtService;
import io.quarkus.mailer.MockMailbox;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Map;
import java.util.Set;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Reservas de día con PostgreSQL: un día por local, reservas propias frente a gestión y calendario por rango.
 */
@QuarkusTest
class ReservasDiaTest {

    private static final Set<String> SOCIO = Set.of("reservations.listar", "reservations.crear", "reservations.cancelar");
    private static final Set<String> JUNTA = Set.of("reservations.listar", "reservations.crear", "reservations.cancelar",
        "reservations.aprobar");

    @Inject
    JwtService jwtService;

    @Inject
    EntityManager em;

    @Inject
    MockMailbox mailbox;

    private Integer local;
    private Integer ana;
    private Integer luis;
    private final LocalDate manana = LocalDate.now().plusDays(1);

    @BeforeEach
    void preparar() {
        String sufijo = String.valueOf(System.nanoTime());
        QuarkusTransaction.requiringNew().run(() -> {
            local = ((Number) em.createNativeQuery("INSERT INTO locales (codigo, nombre) VALUES (:c, :c) RETURNING id")
                .setParameter("c", "RD-" + sufijo).getSingleResult()).intValue();
            ana = crearUsuario("Ana " + sufijo);
            luis = crearUsuario("Luis " + sufijo);
        });
    }

    @Test
    void reservaParaUnoMismoSinIndicarUsuarioNiLocal() {
        como(socio(ana)).contentType(ContentType.JSON)
            .body(Map.of("fechaReserva", manana.toString(), "descripcion", "Cumpleaños"))
            .post("/api/reservations/day")
            .then().statusCode(201)
            .body("data.usuarioId", equalTo(ana))
            .body("data.localId", equalTo(local))
            .body("data.usuarioNombre", equalTo(nombreDe(ana)))
            .body("data.descripcion", equalTo("Cumpleaños"));
    }

    @Test
    void unDiaSoloPuedeReservarloUnSocio() {
        reservar(ana, manana).then().statusCode(201);
        reservar(luis, manana).then().statusCode(409).body("error", equalTo("DIA_OCUPADO"));
        reservar(ana, manana).then().statusCode(409).body("error", equalTo("DIA_OCUPADO"));
    }

    @Test
    void trasCancelarSePuedeVolverAReservarElMismoDia() {
        Integer id = reservar(ana, manana).then().statusCode(201).extract().path("data.id");
        como(socio(ana)).delete("/api/reservations/day/" + id).then().statusCode(204);
        reservar(ana, manana).then().statusCode(201);
        Integer id2 = como(socio(ana)).get("/api/reservations/day?desde=" + manana + "&hasta=" + manana)
            .then().statusCode(200).body("data", hasSize(1)).extract().path("data[0].id");
        como(socio(ana)).delete("/api/reservations/day/" + id2).then().statusCode(204);
        reservar(luis, manana).then().statusCode(201);
    }

    @Test
    void unSocioNoGestionaReservasAjenas() {
        Integer deAna = reservar(ana, manana).then().statusCode(201).extract().path("data.id");

        como(socio(luis)).delete("/api/reservations/day/" + deAna)
            .then().statusCode(403).body("error", equalTo("RESERVA_NO_PROPIA"));
        como(socio(luis)).contentType(ContentType.JSON)
            .body(Map.of("usuarioId", ana, "fechaReserva", manana.plusDays(1).toString()))
            .post("/api/reservations/day")
            .then().statusCode(403).body("error", equalTo("RESERVA_NO_PROPIA"));
    }

    @Test
    void conPermisoDeGestionSeReservaYCancelaParaOtros() {
        String gestor = token(luis, Set.of("reservations.crear", "reservations.cancelar", "reservations.editar"));
        Integer id = como(gestor).contentType(ContentType.JSON)
            .body(Map.of("usuarioId", ana, "fechaReserva", manana.toString()))
            .post("/api/reservations/day")
            .then().statusCode(201).body("data.usuarioId", equalTo(ana)).extract().path("data.id");
        como(gestor).delete("/api/reservations/day/" + id).then().statusCode(204);
    }

    @Test
    void elCalendarioDevuelveElRangoOrdenadoConNombres() {
        reservar(luis, manana.plusDays(2)).then().statusCode(201);
        reservar(ana, manana).then().statusCode(201);
        reservar(ana, manana.plusDays(40)).then().statusCode(201);

        como(socio(ana)).get("/api/reservations/day?desde=" + manana + "&hasta=" + manana.plusDays(30) + "&pageSize=100")
            .then().statusCode(200)
            .body("data.fechaReserva", contains(manana.toString(), manana.plusDays(2).toString()))
            .body("data.usuarioNombre", contains(nombreDe(ana), nombreDe(luis)));

        como(socio(ana)).get("/api/reservations/day?desde=" + manana.plusDays(3) + "&hasta=" + manana)
            .then().statusCode(400).body("error", equalTo("FECHA_INVALIDA"));
    }

    @Test
    void losDiasPasadosNiSeReservanNiSeCancelan() {
        reservar(ana, LocalDate.now().minusDays(1))
            .then().statusCode(400).body("error", equalTo("FECHA_INVALIDA"));

        Integer pasada = QuarkusTransaction.requiringNew().call(() -> ((Number) em.createNativeQuery(
                "INSERT INTO reservas_day (usuario_id, local_id, fecha_reserva) VALUES (:u, :l, :f) RETURNING id")
            .setParameter("u", ana).setParameter("l", local).setParameter("f", LocalDate.now().minusDays(3))
            .getSingleResult()).intValue());
        como(socio(ana)).delete("/api/reservations/day/" + pasada)
            .then().statusCode(409).body("error", equalTo("RESERVA_PASADA"));
    }

    @Test
    void losDiasComunesNoSePuedenReservar() {
        String gestor = token(luis, Set.of("reservations.listar", "reservations.editar"));
        como(socio(ana)).contentType(ContentType.JSON)
            .body(Map.of("fecha", manana.toString(), "titulo", "Fiestas"))
            .post("/api/reservations/dias-comunes")
            .then().statusCode(403);

        Integer id = como(gestor).contentType(ContentType.JSON)
            .body(Map.of("fecha", manana.toString(), "titulo", "  Fiestas patronales "))
            .post("/api/reservations/dias-comunes")
            .then().statusCode(201).body("data.titulo", equalTo("Fiestas patronales")).extract().path("data.id");

        reservar(ana, manana).then().statusCode(409).body("error", equalTo("DIA_COMUN"));
        como(socio(ana)).get("/api/reservations/dias-comunes?desde=" + manana + "&hasta=" + manana)
            .then().statusCode(200).body("data.titulo", contains("Fiestas patronales"));
        como(gestor).contentType(ContentType.JSON)
            .body(Map.of("fecha", manana.toString(), "titulo", "Otra"))
            .post("/api/reservations/dias-comunes")
            .then().statusCode(409).body("error", equalTo("DIA_COMUN"));

        como(gestor).delete("/api/reservations/dias-comunes/" + id).then().statusCode(204);
        reservar(ana, manana).then().statusCode(201);
    }

    @Test
    void unDiaYaReservadoNoSeMarcaComunHastaCancelarLaReserva() {
        reservar(ana, manana).then().statusCode(201);
        como(token(luis, Set.of("reservations.editar"))).contentType(ContentType.JSON)
            .body(Map.of("fecha", manana.toString(), "titulo", "Reunión"))
            .post("/api/reservations/dias-comunes")
            .then().statusCode(409).body("error", equalTo("DIA_OCUPADO"));
    }

    @Test
    void laReservaDeUnSocioQuedaPendienteYOcupaElDia() {
        Integer id = reservar(ana, manana).then().statusCode(201)
            .body("data.confirmada", equalTo(false)).extract().path("data.id");
        reservar(luis, manana).then().statusCode(409).body("error", equalTo("DIA_OCUPADO"));
        como(token(luis, JUNTA)).get("/api/reservations/day/pendientes").then().statusCode(200)
            .body("data.id", contains(id)).body("data[0].usuarioNombre", equalTo(nombreDe(ana)));
        // Un socio no aprueba ni ve las pendientes
        como(socio(luis)).get("/api/reservations/day/pendientes").then().statusCode(403);
        como(socio(luis)).post("/api/reservations/day/" + id + "/aprobar").then().statusCode(403);
    }

    @Test
    void alAprobarSeAvisaAlSocio() throws InterruptedException {
        mailbox.clear();
        Integer id = reservar(ana, manana).then().statusCode(201).extract().path("data.id");
        como(token(luis, JUNTA)).post("/api/reservations/day/" + id + "/aprobar").then().statusCode(200)
            .body("data.confirmada", equalTo(true));
        como(token(luis, JUNTA)).post("/api/reservations/day/" + id + "/aprobar").then().statusCode(409)
            .body("error", equalTo("YA_DECIDIDA"));
        como(token(luis, JUNTA)).get("/api/reservations/day/pendientes").then().statusCode(200).body("data", hasSize(0));
        String email = correoDe(ana);
        for (int i = 0; i < 50 && mailbox.getMailsSentTo(email).isEmpty(); i++) {
            Thread.sleep(100);
        }
        assertTrue(mailbox.getMailsSentTo(email).stream().anyMatch(m -> m.getSubject().startsWith("Reserva aprobada")));
    }

    @Test
    void rechazarExigeMotivoYLiberaElDia() {
        Integer id = reservar(ana, manana).then().statusCode(201).extract().path("data.id");
        como(token(luis, JUNTA)).contentType(ContentType.JSON).body(Map.of("motivo", " "))
            .post("/api/reservations/day/" + id + "/rechazar").then().statusCode(400);
        como(token(luis, JUNTA)).contentType(ContentType.JSON).body(Map.of("motivo", "Ese día hay obras"))
            .post("/api/reservations/day/" + id + "/rechazar").then().statusCode(200)
            .body("data.rechazada", equalTo(true)).body("data.cancelada", equalTo(true))
            .body("data.motivoCancelacion", equalTo("Ese día hay obras"));
        reservar(luis, manana).then().statusCode(201);
    }

    @Test
    void quienApruebaReservaYaAprobadoYPuedeCancelarla() {
        Integer id = como(token(ana, JUNTA)).contentType(ContentType.JSON).body(Map.of("fechaReserva", manana.toString()))
            .post("/api/reservations/day").then().statusCode(201).body("data.confirmada", equalTo(true))
            .extract().path("data.id");
        como(token(ana, JUNTA)).delete("/api/reservations/day/" + id).then().statusCode(204);
        reservar(luis, manana).then().statusCode(201);
    }

    @Test
    void unaReservaAprobadaSePuedeCancelar() {
        Integer id = reservar(ana, manana).then().statusCode(201).extract().path("data.id");
        como(token(luis, JUNTA)).post("/api/reservations/day/" + id + "/aprobar").then().statusCode(200);
        como(socio(ana)).delete("/api/reservations/day/" + id).then().statusCode(204);
    }

    private Integer crearUsuario(String nombre) {
        return ((Number) em.createNativeQuery("INSERT INTO usuarios (nombre, email, local_id, es_god, activo, fecha_creacion) "
                + "VALUES (:n, :e, :l, false, true, now()) RETURNING id")
            .setParameter("n", nombre)
            .setParameter("e", nombre.replace(' ', '.').toLowerCase() + "@example.com")
            .setParameter("l", local)
            .getSingleResult()).intValue();
    }

    private String correoDe(Integer usuarioId) {
        return QuarkusTransaction.requiringNew().call(() -> (String) em
            .createNativeQuery("SELECT email FROM usuarios WHERE id = :id").setParameter("id", usuarioId)
            .getSingleResult());
    }

    private String nombreDe(Integer usuarioId) {
        return QuarkusTransaction.requiringNew().call(() -> (String) em
            .createNativeQuery("SELECT nombre FROM usuarios WHERE id = :id").setParameter("id", usuarioId)
            .getSingleResult());
    }

    private io.restassured.response.Response reservar(Integer usuario, LocalDate fecha) {
        return como(socio(usuario)).contentType(ContentType.JSON)
            .body(Map.of("fechaReserva", fecha.toString()))
            .post("/api/reservations/day");
    }

    private String socio(Integer usuario) {
        return token(usuario, SOCIO);
    }

    private String token(Integer usuario, Set<String> permisos) {
        return jwtService.generarJwt(usuario, "u" + usuario + "@example.com", local, false, permisos, "test-device");
    }

    private RequestSpecification como(String token) {
        return given().header("Authorization", "Bearer " + token);
    }
}
