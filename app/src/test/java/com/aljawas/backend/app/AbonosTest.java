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

/** Abono a socios: lo contrario del cargo (sobrante de una derrama, descuentos, errores). */
@QuarkusTest
class AbonosTest {

    private static final Set<String> TESORERO = Set.of("payments.listar", "payments.procesar");

    @Inject
    JwtService jwtService;

    @Inject
    EntityManager em;

    private Integer local;
    private Integer ana;
    private Integer luis;
    private Integer tere;
    private Integer caja;
    private final String hoy = LocalDate.now().toString();

    @BeforeEach
    void preparar() {
        String sufijo = String.valueOf(System.nanoTime());
        local = como(god()).body(Map.of("codigo", "AB-" + sufijo, "nombre", "Local abonos"))
            .post("/api/locales").then().statusCode(201).extract().path("data.id");
        QuarkusTransaction.requiringNew().run(() -> {
            ana = crearUsuario("ana" + sufijo);
            luis = crearUsuario("luis" + sufijo);
            tere = crearUsuario("tere" + sufijo);
        });
        caja = como(tesorero()).get("/api/tesoreria/cuentas").then().statusCode(200).extract().path("data[0].id");
    }

    @Test
    void sobranteDeUnaDerramaQuedaAFavorDeQuienPagoYSeDescuentaDelIngreso() {
        como(tesorero()).body(Map.of("fecha", hoy, "concepto", "Derrama tejado", "importe", 25, "usuarioIds", List.of(ana, luis)))
            .post("/api/tesoreria/cargos").then().statusCode(201).body("data.creados", equalTo(2));
        apuntar(Map.of("tipo", "COBRO", "fecha", hoy, "concepto", "Pago derrama", "importe", 25, "cuentaId", caja,
            "usuarioId", ana)).then().statusCode(201);

        como(tesorero()).body(Map.of("fecha", hoy, "concepto", "Sobrante derrama tejado", "importe", 5,
                "usuarioIds", List.of(ana, luis)))
            .post("/api/tesoreria/abonos").then().statusCode(201).body("data.creados", equalTo(2));

        como(tesorero()).get("/api/tesoreria/socios").then().statusCode(200)
            .body("data.find { it.usuarioId == " + ana + " }.saldo", equalTo(-5.0f))
            .body("data.find { it.usuarioId == " + luis + " }.saldo", equalTo(20.0f));
        como(tesorero()).get("/api/tesoreria/resumen").then().statusCode(200)
            .body("data.ingresos", equalTo(40.0f))
            .body("data.debenSocios", equalTo(20.0f))
            .body("data.seDebeASocios", equalTo(5.0f))
            .body("data.porCategoria.find { it.nombre == 'Aportaciones extraordinarias' }.importe", equalTo(40.0f));

        // A Ana se le devuelve lo que tiene a favor: queda a cero y sale de la caja
        apuntar(Map.of("tipo", "PAGO_SOCIO", "fecha", hoy, "concepto", "Devolución sobrante", "importe", 5,
            "cuentaId", caja, "usuarioId", ana)).then().statusCode(201);
        como(tesorero()).get("/api/tesoreria/socios").then()
            .body("data.find { it.usuarioId == " + ana + " }.saldo", equalTo(0.0f));
        como(tesorero()).get("/api/tesoreria/cuentas").then()
            .body("data.find { it.id == " + caja + " }.saldo", equalTo(20.0f));
    }

    @Test
    void abonoSueltoConCategoriaDeIngreso() {
        apuntar(Map.of("tipo", "ABONO", "fecha", hoy, "concepto", "Descuento", "importe", 3, "usuarioId", luis))
            .then().statusCode(201).body("data.tipo", equalTo("ABONO")).body("data.efectoSocio", equalTo(-3));
        Integer gasto = como(tesorero()).get("/api/tesoreria/categorias").then().statusCode(200)
            .extract().path("data.find { it.tipo == 'GASTO' }.id");
        apuntar(Map.of("tipo", "ABONO", "fecha", hoy, "concepto", "Mal", "importe", 3, "usuarioId", luis,
            "categoriaId", gasto)).then().statusCode(400);
    }

    private io.restassured.response.Response apuntar(Map<String, Object> cuerpo) {
        return como(tesorero()).body(cuerpo).post("/api/tesoreria/movimientos");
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
