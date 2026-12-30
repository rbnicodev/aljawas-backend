package com.aljawas.backend.app;

import com.aljawas.backend.auth.service.JwtService;
import com.aljawas.backend.payments.service.AvisosDeuda;
import com.aljawas.backend.payments.service.CuotasService;
import io.quarkus.mailer.Mail;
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
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Email a los socios con deuda: el día del mes configurado (una vez al mes) y a mano desde tesorería. */
@QuarkusTest
class AvisosDeudaTest {

    private static final Set<String> TESORERO = Set.of("payments.listar", "payments.procesar");

    @Inject
    JwtService jwtService;

    @Inject
    AvisosDeuda avisos;

    @Inject
    MockMailbox mailbox;

    @Inject
    CuotasService cuotas;

    @Inject
    EntityManager em;

    private Integer local;
    private Integer ana;
    private Integer luis;
    private Integer tere;
    private String sufijo;

    @BeforeEach
    void preparar() {
        mailbox.clear();
        sufijo = String.valueOf(System.nanoTime());
        local = como(god()).body(Map.of("codigo", "AD-" + sufijo, "nombre", "El Cuartelillo"))
            .post("/api/locales").then().statusCode(201).extract().path("data.id");
        QuarkusTransaction.requiringNew().run(() -> {
            ana = crearUsuario("ana");
            luis = crearUsuario("luis");
            tere = crearUsuario("tere");
        });
        como(tesorero()).body(Map.of("fecha", LocalDate.now().toString(), "concepto", "Derrama", "importe", 25,
                "usuarioIds", List.of(ana)))
            .post("/api/tesoreria/cargos").then().statusCode(201);
    }

    @Test
    void tesoreriaAvisaAManoSoloAQuienDebe() {
        como(tesorero()).get("/api/tesoreria/aviso-deudas").then().statusCode(200).body("data.dia", equalTo(5));
        como(tesorero()).post("/api/tesoreria/aviso-deudas/enviar").then().statusCode(200)
            .body("data.enviados", equalTo(1)).body("data.fallidos", equalTo(0));

        List<Mail> aAna = mailbox.getMailsSentTo(email("ana"));
        assertEquals(1, aAna.size());
        assertTrue(aAna.get(0).getSubject().contains("25,00"), aAna.get(0).getSubject());
        assertTrue(aAna.get(0).getText().contains("El Cuartelillo"));
        assertEquals(0, mailbox.getMailsSentTo(email("luis")).size());

        como(tesorero()).get("/api/tesoreria/aviso-deudas").then().statusCode(200)
            .body("data.ultimoEnviados", equalTo(1)).body("data.ultimoEnvio", notNullValue());
        // Un socio sin permisos de tesorería no puede
        String socio = jwtService.generarJwt(luis, email("luis"), local, false, Set.of("payments.listar"), "t");
        como(socio).post("/api/tesoreria/aviso-deudas/enviar").then().statusCode(403);
    }

    /** Luis solo debe la cuota del mes que viene, cargada por adelantado: no se le reclama hasta que empiece. */
    @Test
    void noSeReclamaLaCuotaDeUnMesQueNoHaEmpezado() {
        YearMonth mes = YearMonth.now();
        como(tesorero()).body(Map.of("importe", 10)).put("/api/tesoreria/cuota").then().statusCode(200);
        assertEquals(3, cuotas.generarPendientes(local, mes.atEndOfMonth()));
        como(tesorero()).post("/api/tesoreria/aviso-deudas/enviar").then().statusCode(200).body("data.enviados", equalTo(1));
        assertEquals(0, mailbox.getMailsSentTo(email("luis")).size());
        assertTrue(mailbox.getMailsSentTo(email("ana")).get(0).getSubject().contains("25,00"));

        avisos.enviarSiToca(mes.plusMonths(1).atDay(5));
        assertTrue(mailbox.getMailsSentTo(email("luis")).get(0).getSubject().contains("10,00"));
        assertTrue(mailbox.getMailsSentTo(email("ana")).get(1).getSubject().contains("35,00"));
    }

    @Test
    void elDiaConfiguradoSaleUnaVezAlMesYEnMesesCortosElUltimoDia() {
        como(tesorero()).body(Map.of("dia", 31)).put("/api/tesoreria/aviso-deudas").then().statusCode(200)
            .body("data.dia", equalTo(31));
        avisos.enviarSiToca(LocalDate.of(2091, 2, 27));
        assertEquals(0, mailbox.getMailsSentTo(email("ana")).size());
        avisos.enviarSiToca(LocalDate.of(2091, 2, 28));
        assertEquals(1, mailbox.getMailsSentTo(email("ana")).size());
        avisos.enviarSiToca(LocalDate.of(2091, 2, 28));
        avisos.enviarSiToca(LocalDate.of(2091, 3, 2));
        assertEquals(1, mailbox.getMailsSentTo(email("ana")).size());
    }

    @Test
    void conCeroNoSeEnviaYElDiaSeValida() {
        como(tesorero()).body(Map.of("dia", 0)).put("/api/tesoreria/aviso-deudas").then().statusCode(200);
        avisos.enviarSiToca(LocalDate.of(2092, 1, 1));
        assertEquals(0, mailbox.getMailsSentTo(email("ana")).size());
        como(tesorero()).body(Map.of("dia", 32)).put("/api/tesoreria/aviso-deudas").then().statusCode(400);
    }

    private String email(String nombre) {
        return nombre + "." + sufijo + "@example.com";
    }

    private Integer crearUsuario(String nombre) {
        return ((Number) em.createNativeQuery("INSERT INTO usuarios (nombre, email, local_id, es_god, activo, fecha_creacion) "
                + "VALUES (:n, :e, :l, false, true, now()) RETURNING id")
            .setParameter("n", nombre).setParameter("e", email(nombre)).setParameter("l", local)
            .getSingleResult()).intValue();
    }

    private String god() {
        return jwtService.generarJwt(1, "god@aljawas.local", null, true, Set.of(), "t");
    }

    private String tesorero() {
        return jwtService.generarJwt(tere, email("tere"), local, false, TESORERO, "t");
    }

    private static RequestSpecification como(String token) {
        return given().header("Authorization", "Bearer " + token).contentType(ContentType.JSON);
    }
}
