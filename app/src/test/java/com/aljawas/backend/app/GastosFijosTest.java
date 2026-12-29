package com.aljawas.backend.app;

import com.aljawas.backend.auth.service.JwtService;
import com.aljawas.backend.payments.dto.GastoFijoRequest;
import com.aljawas.backend.payments.service.GastosFijosService;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** Gastos fijos mensuales: los paga un socio (se le abona) o el local (pago pendiente hasta pagarlo, o domiciliado). */
@QuarkusTest
class GastosFijosTest {

    private static final Set<String> TESORERO = Set.of("payments.listar", "payments.procesar");

    @Inject
    JwtService jwtService;

    @Inject
    EntityManager em;

    @Inject
    GastosFijosService gastosFijos;

    private Integer local;
    private Integer ruben;
    private Integer tere;
    private Integer caja;
    private Integer suministros;

    @BeforeEach
    void preparar() {
        String sufijo = String.valueOf(System.nanoTime());
        local = como(god()).body(Map.of("codigo", "GF-" + sufijo, "nombre", "Local gastos fijos"))
            .post("/api/locales").then().statusCode(201).extract().path("data.id");
        QuarkusTransaction.requiringNew().run(() -> {
            ruben = crearUsuario("ruben" + sufijo);
            tere = crearUsuario("tere" + sufijo);
        });
        caja = como(tesorero()).get("/api/tesoreria/cuentas").then().statusCode(200).extract().path("data[0].id");
        suministros = como(tesorero()).get("/api/tesoreria/categorias").then().statusCode(200)
            .extract().path("data.find { it.tipo == 'GASTO' }.id");
    }

    @Test
    void cadaMesSeApuntaUnaVezCuandoLlegaSuDia() {
        LocalDate tres = LocalDate.of(2090, 3, 3);
        Integer internet = gastosFijos.crear(local, req("Internet", 10, ruben, null, 1, true), tres).id();
        Integer alquiler = gastosFijos.crear(local, req("Alquiler", 300, null, caja, 5, true), tres).id();

        // El día 3 solo toca internet (día 1); el alquiler espera al 5
        assertEquals(1, apuntes(internet));
        assertEquals(0, apuntes(alquiler));
        gastosFijos.apuntarTodos(LocalDate.of(2090, 3, 5));
        gastosFijos.apuntarTodos(LocalDate.of(2090, 3, 20));
        assertEquals(1, apuntes(internet));
        assertEquals(1, apuntes(alquiler));

        // Internet queda a favor de Rubén (gasto de socio ya aprobado); el alquiler queda pendiente de pagar
        como(tesorero()).get("/api/tesoreria/socios").then().statusCode(200)
            .body("data.find { it.usuarioId == " + ruben + " }.saldo", equalTo(-10.0f))
            .body("data.find { it.usuarioId == " + ruben + " }.gastosPendientes", equalTo(0));
        como(tesorero()).get("/api/tesoreria/cuentas").then()
            .body("data.find { it.id == " + caja + " }.saldo", equalTo(0.0f));
        como(tesorero()).get("/api/tesoreria/pagos-pendientes").then().statusCode(200)
            .body("data", hasSize(1))
            .body("data[0].concepto", equalTo("Alquiler (marzo 2090)"))
            .body("data[0].fecha", equalTo("2090-03-05"))
            .body("data[0].cuentaId", equalTo(caja));
        como(tesorero()).get("/api/tesoreria/movimientos?usuarioId=" + ruben).then().statusCode(200)
            .body("data[0].tipo", equalTo("GASTO_SOCIO"))
            .body("data[0].estado", equalTo("CONFIRMADO"))
            .body("data[0].concepto", equalTo("Internet (marzo 2090)"))
            .body("data[0].fecha", equalTo("2090-03-01"));
        como(tesorero()).get("/api/tesoreria/gastos-fijos").then().statusCode(200)
            .body("data", hasSize(2))
            .body("data.find { it.id == " + internet + " }.ultimoMes", equalTo("2090-03"))
            .body("data.find { it.id == " + internet + " }.usuarioId", equalTo(ruben))
            .body("data.find { it.id == " + alquiler + " }.cuentaId", equalTo(caja));
    }

    /** El servidor estuvo parado el último día del mes. */
    @Test
    void loQueFaltoAFinDeMesSeApuntaLosPrimerosDiasDelSiguiente() {
        gastosFijos.crear(local, req("Alquiler", 300, null, caja, 31, true), LocalDate.of(2090, 1, 10));
        gastosFijos.apuntarTodos(LocalDate.of(2090, 1, 30));
        como(tesorero()).get("/api/tesoreria/pagos-pendientes").then().body("data", hasSize(0));
        gastosFijos.apuntarTodos(LocalDate.of(2090, 2, 2));
        gastosFijos.apuntarTodos(LocalDate.of(2090, 2, 3));
        como(tesorero()).get("/api/tesoreria/pagos-pendientes").then()
            .body("data", hasSize(1)).body("data[0].fecha", equalTo("2090-01-31"));
    }

    @Test
    void elPagoPendienteSoloSaleDeLaCuentaAlPagarlo() {
        LocalDate marzo = LocalDate.of(2090, 3, 10);
        Integer alquiler = gastosFijos.crear(local, req("Alquiler", 300, null, caja, 1, true), marzo).id();
        Integer pendiente = como(tesorero()).get("/api/tesoreria/pagos-pendientes").then().extract().path("data[0].id");

        // Se paga más tarde y con otro importe: sale de la caja con la fecha real
        Integer gasto = como(tesorero()).body(Map.of("fecha", "2090-03-12", "cuentaId", caja, "importe", 310))
            .post("/api/tesoreria/pagos-pendientes/" + pendiente + "/pagar").then().statusCode(200)
            .body("data.tipo", equalTo("GASTO"))
            .body("data.fecha", equalTo("2090-03-12"))
            .body("data.origen", equalTo("GASTO_FIJO"))
            .extract().path("data.id");
        como(tesorero()).get("/api/tesoreria/cuentas").then()
            .body("data.find { it.id == " + caja + " }.saldo", equalTo(-310.0f));
        como(tesorero()).get("/api/tesoreria/pagos-pendientes").then().body("data", hasSize(0));
        como(tesorero()).body(Map.of("fecha", "2090-03-12", "cuentaId", caja))
            .post("/api/tesoreria/pagos-pendientes/" + pendiente + "/pagar").then().statusCode(409);

        // Anular el gasto devuelve la deuda a pendiente; y el mes no se vuelve a generar
        como(tesorero()).body(Map.of("motivo", "Error")).post("/api/tesoreria/movimientos/" + gasto + "/anular")
            .then().statusCode(200);
        como(tesorero()).get("/api/tesoreria/pagos-pendientes").then().body("data", hasSize(1));
        gastosFijos.apuntarTodos(LocalDate.of(2090, 3, 20));
        assertEquals(1, apuntes(alquiler));

        // Descartar: deja de estar pendiente sin mover dinero
        como(tesorero()).body(Map.of("motivo", "Este mes no se cobró"))
            .post("/api/tesoreria/pagos-pendientes/" + pendiente + "/descartar").then().statusCode(204);
        como(tesorero()).get("/api/tesoreria/pagos-pendientes").then().body("data", hasSize(0));
        como(tesorero()).get("/api/tesoreria/cuentas").then()
            .body("data.find { it.id == " + caja + " }.saldo", equalTo(0.0f));
    }

    @Test
    void elDomiciliadoSeApuntaDirectamente() {
        Integer luz = gastosFijos.crear(local, new GastoFijoRequest("Luz", BigDecimal.valueOf(40), suministros, null, caja, 1,
            true, true, true), LocalDate.of(2090, 3, 10)).id();
        assertEquals(1, apuntes(luz));
        como(tesorero()).get("/api/tesoreria/pagos-pendientes").then().body("data", hasSize(0));
        como(tesorero()).get("/api/tesoreria/cuentas").then()
            .body("data.find { it.id == " + caja + " }.saldo", equalTo(-40.0f));
    }

    @Test
    void cambiarPausarYBorrarSoloAfectaALoQueViene() {
        LocalDate marzo = LocalDate.of(2090, 3, 10);
        Integer internet = gastosFijos.crear(local, req("Internet", 10, ruben, null, 1, true), marzo).id();
        gastosFijos.actualizar(local, internet, req("Internet fibra", 12, ruben, null, 31, true), marzo);
        assertEquals(1, apuntes(internet));

        // Día 31 en abril (30 días) = el último día
        gastosFijos.apuntarTodos(LocalDate.of(2090, 4, 29));
        assertEquals(1, apuntes(internet));
        gastosFijos.apuntarTodos(LocalDate.of(2090, 4, 30));
        assertEquals(2, apuntes(internet));
        como(tesorero()).get("/api/tesoreria/socios").then()
            .body("data.find { it.usuarioId == " + ruben + " }.saldo", equalTo(-22.0f));

        // Pausado no se apunta; borrado tampoco, y lo anterior se queda
        gastosFijos.actualizar(local, internet, pausado("Internet fibra", 12, ruben, 1), LocalDate.of(2090, 5, 2));
        assertEquals(2, apuntes(internet));
        como(tesorero()).delete("/api/tesoreria/gastos-fijos/" + internet).then().statusCode(204);
        gastosFijos.apuntarTodos(LocalDate.of(2090, 6, 2));
        assertEquals(2, apuntes(internet));
    }

    @Test
    void sinEsteMesEmpiezaElSiguiente() {
        Integer luz = gastosFijos.crear(local, req("Luz", 40, null, caja, 1, false), LocalDate.of(2090, 3, 10)).id();
        assertEquals(0, apuntes(luz));
        gastosFijos.apuntarTodos(LocalDate.of(2090, 4, 1));
        assertEquals(1, apuntes(luz));
    }

    @Test
    void validacionesPorApi() {
        Map<String, Object> base = new HashMap<>(Map.of("concepto", "Internet", "importe", 10, "categoriaId", suministros,
            "dia", 1, "esteMes", false));
        Map<String, Object> ambos = new HashMap<>(base);
        ambos.put("usuarioId", ruben);
        ambos.put("cuentaId", caja);
        como(tesorero()).body(ambos).post("/api/tesoreria/gastos-fijos").then().statusCode(400);
        como(tesorero()).body(base).post("/api/tesoreria/gastos-fijos").then().statusCode(400);

        Integer ingreso = como(tesorero()).get("/api/tesoreria/categorias").then()
            .extract().path("data.find { it.tipo == 'INGRESO' }.id");
        Map<String, Object> malaCategoria = new HashMap<>(base);
        malaCategoria.put("usuarioId", ruben);
        malaCategoria.put("categoriaId", ingreso);
        como(tesorero()).body(malaCategoria).post("/api/tesoreria/gastos-fijos").then().statusCode(400);

        Map<String, Object> bien = new HashMap<>(base);
        bien.put("usuarioId", ruben);
        Integer id = como(tesorero()).body(bien).post("/api/tesoreria/gastos-fijos").then().statusCode(201)
            .body("data.usuarioNombre", equalTo(como(tesorero()).get("/api/tesoreria/socios/" + ruben).then()
                .extract().path("data.nombre")))
            .body("data.ultimoMes", equalTo(null))
            .extract().path("data.id");
        bien.put("importe", 15);
        como(tesorero()).body(bien).put("/api/tesoreria/gastos-fijos/" + id).then().statusCode(200)
            .body("data.importe", equalTo(15.0f));
        como(socio()).get("/api/tesoreria/gastos-fijos").then().statusCode(403);
    }

    /** Activo; {@code esteMes} decide (al crear) si el mes en curso ya cuenta. */
    private GastoFijoRequest req(String concepto, int importe, Integer usuario, Integer cuenta, int dia, boolean esteMes) {
        return new GastoFijoRequest(concepto, BigDecimal.valueOf(importe), suministros, usuario, cuenta, dia, true, false, esteMes);
    }

    private GastoFijoRequest pausado(String concepto, int importe, Integer usuario, int dia) {
        return new GastoFijoRequest(concepto, BigDecimal.valueOf(importe), suministros, usuario, null, dia, false, false, null);
    }

    /** Meses generados: movimientos no anulados más pagos pendientes de meses sin movimiento. */
    private int apuntes(Integer gastoFijo) {
        return ((Number) em.createNativeQuery("SELECT COUNT(DISTINCT periodo) FROM ("
                + "SELECT SUBSTRING(origen_ref FROM POSITION(':' IN origen_ref) + 1) AS periodo FROM movimientos "
                + "WHERE origen = 'GASTO_FIJO' AND origen_ref LIKE :ref AND NOT anulado "
                + "UNION ALL SELECT periodo FROM pagos_pendientes WHERE gasto_fijo_id = :id) t")
            .setParameter("ref", gastoFijo + ":%").setParameter("id", gastoFijo).getSingleResult()).intValue();
    }

    private String socio() {
        return jwtService.generarJwt(ruben, "ruben@example.com", local, false, Set.of(), "t");
    }

    private Integer crearUsuario(String nombre) {
        return ((Number) em.createNativeQuery("INSERT INTO usuarios (nombre, email, local_id, es_god, activo, fecha_creacion) "
                + "VALUES (:n, :e, :l, false, true, now()) RETURNING id")
            .setParameter("n", nombre).setParameter("e", nombre + "@example.com").setParameter("l", local)
            .getSingleResult()).intValue();
    }

    private String god() {
        return jwtService.generarJwt(1, "god@aljawas.local", null, true, Set.of(), "t");
    }

    private String tesorero() {
        return jwtService.generarJwt(tere, "tere@example.com", local, false, TESORERO, "t");
    }

    private static RequestSpecification como(String token) {
        return given().header("Authorization", "Bearer " + token).contentType(ContentType.JSON);
    }
}
