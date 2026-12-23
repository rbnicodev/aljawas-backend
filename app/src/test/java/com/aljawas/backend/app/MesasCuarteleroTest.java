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

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Próximos turnos, plazos al crear y el perfil Cuartelero (mesas.gestionar): reserva en nombre de otros y sin plazos.
 */
@QuarkusTest
class MesasCuarteleroTest {

    private static final Set<String> SOCIO = Set.of("mesas.listar", "mesas.reservar");
    private static final Set<String> CUARTELERO = Set.of("mesas.listar", "mesas.reservar", "mesas.gestionar",
        "menus.crear", "menus.editar");

    @Inject
    JwtService jwtService;

    @Inject
    EntityManager em;

    private Integer local;
    private Integer ana;
    private Integer luis;
    private Integer programa;
    private Integer turno;
    private Integer principal;

    @BeforeEach
    void preparar() {
        local = como(god()).contentType(ContentType.JSON)
            .body(Map.of("codigo", "CUART-" + System.nanoTime(), "nombre", "Local cuartelero"))
            .post("/api/locales").then().statusCode(201).extract().path("data.id");
        String sufijo = String.valueOf(System.nanoTime());
        QuarkusTransaction.requiringNew().run(() -> {
            ana = crearUsuario("Ana " + sufijo);
            luis = crearUsuario("Luis " + sufijo);
        });

        como(gestor()).contentType(ContentType.JSON)
            .body(Map.of("nombre", "Sábado comida", "orden", 1, "diasDesdeInicio", 0, "horaInicio", "14:00:00"))
            .post("/api/mesas/plantillas?localId=" + local).then().statusCode(201);
        programa = como(gestor()).contentType(ContentType.JSON)
            .body(Map.of("nombre", "Fiestas", "fechaInicio", LocalDate.now().plusDays(30).toString()))
            .post("/api/mesas/programas?localId=" + local).then().statusCode(201).extract().path("data.id");
        turno = como(gestor()).get("/api/mesas/programas/" + programa + "/turnos")
            .then().statusCode(200).extract().path("data[0].id");
        como(cuartelero(luis)).contentType(ContentType.JSON)
            .body(Map.of("precioMenuAdulto", 18, "precioMenuNino", 0))
            .put("/api/mesas/turnos/" + turno + "/menu/precios").then().statusCode(200);
        principal = como(cuartelero(luis)).contentType(ContentType.JSON)
            .body(Map.of("tipo", "principal", "nombre", "Paella"))
            .post("/api/mesas/turnos/" + turno + "/menu/platos").then().statusCode(201).extract().path("data.id");
    }

    @Test
    void losProximosTurnosTraenAforoPreciosPlazoYMiReserva() {
        como(socio(ana)).get("/api/mesas/turnos/proximos")
            .then().statusCode(200)
            .body("data[0].id", equalTo(turno))
            .body("data[0].programaNombre", equalTo("Fiestas"))
            .body("data[0].precioAdulto", equalTo(18.0f))
            .body("data[0].platos", equalTo(1))
            .body("data[0].adultosAforo", equalTo(40))
            .body("data[0].modo", equalTo("LIBRE"))
            .body("data[0].limiteEdicion", notNullValue())
            .body("data[0].miReservaId", nullValue());

        Integer reserva = reservar(socio(ana), Map.of("ninos", 1, "comensales", List.of(Map.of("principalId", principal))))
            .then().statusCode(201).extract().path("data.id");

        como(socio(ana)).get("/api/mesas/turnos/proximos")
            .then().statusCode(200)
            .body("data[0].miReservaId", equalTo(reserva))
            .body("data[0].adultosOcupados", equalTo(1))
            .body("data[0].ninosOcupados", equalTo(1));
    }

    @Test
    void elCuarteleroReservaEnNombreDeOtroSocioYVeSuNombre() {
        reservar(socio(ana), Map.of("comensales", List.of(Map.of("principalId", principal)), "usuarioId", luis))
            .then().statusCode(403).body("error", equalTo("RESERVA_NO_PROPIA"));

        reservar(cuartelero(luis), Map.of("comensales", List.of(Map.of("principalId", principal)), "usuarioId", ana))
            .then().statusCode(201).body("data.usuarioId", equalTo(ana));
        reservar(cuartelero(luis), Map.of("comensales", List.of(Map.of("principalId", principal)), "usuarioId", ana))
            .then().statusCode(409).body("error", equalTo("RESERVA_EXISTENTE"));

        como(cuartelero(luis)).get("/api/mesas/turnos/" + turno + "/reservas")
            .then().statusCode(200).body("data.usuarioNombre", hasItem(nombreDe(ana)));
    }

    @Test
    void cerradoElPlazoSoloReservaElCuartelero() {
        // Límite de edición de 1000 horas: el turno (dentro de 30 días) ya está cerrado
        como(cuartelero(luis)).contentType(ContentType.JSON)
            .body(Map.of("horasLimiteEdicion", 1000))
            .put("/api/mesas/turnos/" + turno + "/limite-edicion").then().statusCode(200);

        como(socio(ana)).get("/api/mesas/turnos/proximos").then().body("data[0].modo", equalTo("CERRADA"));
        reservar(socio(ana), Map.of("comensales", List.of(Map.of("principalId", principal))))
            .then().statusCode(409).body("error", equalTo("FUERA_DE_PLAZO"));

        como(cuartelero(luis)).get("/api/mesas/turnos/proximos").then().body("data[0].modo", equalTo("LIBRE"));
        reservar(cuartelero(luis), Map.of("comensales", List.of(Map.of("principalId", principal)), "usuarioId", ana))
            .then().statusCode(201);
    }

    @Test
    void losLocalesTienenElPerfilCuarteleroConGestionDeMesas() {
        List<?> permisos = QuarkusTransaction.requiringNew().call(() -> em.createNativeQuery("""
                SELECT DISTINCT pe.codigo FROM perfiles pf
                JOIN perfiles_roles pr ON pr.perfil_id = pf.id
                JOIN roles_permisos rp ON rp.rol_id = pr.rol_id
                JOIN permisos pe ON pe.id = rp.permiso_id
                WHERE pf.local_id = :local AND pf.nombre = 'Cuartelero'
                """).setParameter("local", local).getResultList());
        assertTrue(permisos.containsAll(List.of("mesas.gestionar", "menus.editar", "mesas.reservar")), permisos.toString());
    }

    @Test
    void elCuarteleroGestionaProgramasYTurnos() {
        LocalDate inicio = LocalDate.now().plusDays(30);
        Map<String, String> cenaExtra = Map.of("nombre", "Cena extra", "fecha", inicio.toString(), "horaInicio", "21:30:00");
        como(socio(ana)).contentType(ContentType.JSON).body(cenaExtra)
            .post("/api/mesas/programas/" + programa + "/turnos").then().statusCode(403);
        Integer extra = como(cuartelero(luis)).contentType(ContentType.JSON).body(cenaExtra)
            .post("/api/mesas/programas/" + programa + "/turnos").then().statusCode(201)
            .body("data.orden", equalTo(2)).extract().path("data.id");

        // Copiar el menú dos veces no duplica platos
        for (int i = 0; i < 2; i++) {
            como(cuartelero(luis)).contentType(ContentType.JSON).body(Map.of("turnoOrigenId", turno))
                .post("/api/mesas/turnos/" + extra + "/menu/copiar").then().statusCode(200)
                .body("data.precioAdulto", equalTo(18.0f))
                .body("data.platos.size()", equalTo(1));
        }

        // Mover el programa una semana mueve todos sus turnos
        como(cuartelero(luis)).contentType(ContentType.JSON)
            .body(Map.of("nombre", "Fiestas 2027", "fechaInicio", inicio.plusDays(7).toString()))
            .put("/api/mesas/programas/" + programa).then().statusCode(200).body("data.nombre", equalTo("Fiestas 2027"));
        como(socio(ana)).get("/api/mesas/programas/" + programa + "/turnos").then().statusCode(200)
            .body("data.fecha", everyItem(equalTo(inicio.plusDays(7).toString())));
        como(cuartelero(luis)).contentType(ContentType.JSON)
            .body(Map.of("nombre", "Fiestas", "fechaInicio", LocalDate.now().minusDays(1).toString()))
            .put("/api/mesas/programas/" + programa).then().statusCode(400).body("error", equalTo("FECHA_INVALIDA"));

        como(cuartelero(luis)).contentType(ContentType.JSON)
            .body(Map.of("nombre", "Cena de gala", "fecha", inicio.plusDays(8).toString(), "horaInicio", "22:00:00"))
            .put("/api/mesas/turnos/" + extra).then().statusCode(200).body("data.nombre", equalTo("Cena de gala"));

        // Con reservas no se borra ni el turno ni el programa
        Integer reserva = reservar(socio(ana), Map.of("comensales", List.of(Map.of("principalId", principal))))
            .then().statusCode(201).extract().path("data.id");
        como(cuartelero(luis)).delete("/api/mesas/turnos/" + turno).then().statusCode(409).body("error", equalTo("TURNO_CON_RESERVAS"));
        como(cuartelero(luis)).delete("/api/mesas/programas/" + programa).then().statusCode(409).body("error", equalTo("PROGRAMA_CON_RESERVAS"));

        como(cuartelero(luis)).delete("/api/mesas/turnos/" + extra).then().statusCode(204);
        como(cuartelero(luis)).delete("/api/mesas/reservas/" + reserva).then().statusCode(200);
        como(cuartelero(luis)).delete("/api/mesas/programas/" + programa).then().statusCode(204);
        como(socio(ana)).get("/api/mesas/programas").then().statusCode(200).body("data.size()", equalTo(0));
    }

    private io.restassured.response.Response reservar(String token, Map<String, ?> cuerpo) {
        return como(token).contentType(ContentType.JSON).body(cuerpo).post("/api/mesas/turnos/" + turno + "/reservas");
    }

    private Integer crearUsuario(String nombre) {
        return ((Number) em.createNativeQuery("INSERT INTO usuarios (nombre, email, local_id, es_god, activo, fecha_creacion) "
                + "VALUES (:n, :e, :l, false, true, now()) RETURNING id")
            .setParameter("n", nombre)
            .setParameter("e", nombre.replace(' ', '.').toLowerCase() + "@example.com")
            .setParameter("l", local)
            .getSingleResult()).intValue();
    }

    private String nombreDe(Integer usuarioId) {
        return QuarkusTransaction.requiringNew().call(() -> (String) em
            .createNativeQuery("SELECT nombre FROM usuarios WHERE id = :id").setParameter("id", usuarioId)
            .getSingleResult());
    }

    private String god() {
        return jwtService.generarJwt(1, "god@aljawas.local", null, true, Set.of(), "test-device");
    }

    private String gestor() {
        return jwtService.generarJwt(luis, "gestor@example.com", local, false, Set.of("mesas.listar", "mesas.gestionar", "menus.listar",
            "menus.crear", "menus.editar", "menus.eliminar"), "test-device");
    }

    private String socio(Integer usuario) {
        return jwtService.generarJwt(usuario, "u" + usuario + "@example.com", local, false, SOCIO, "test-device");
    }

    private String cuartelero(Integer usuario) {
        return jwtService.generarJwt(usuario, "u" + usuario + "@example.com", local, false, CUARTELERO, "test-device");
    }

    private static RequestSpecification como(String token) {
        return given().header("Authorization", "Bearer " + token);
    }
}
