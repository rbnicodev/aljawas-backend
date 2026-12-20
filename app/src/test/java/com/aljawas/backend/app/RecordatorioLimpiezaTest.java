package com.aljawas.backend.app;

import com.aljawas.backend.auth.service.JwtService;
import com.aljawas.backend.reservations.service.RecordatoriosLimpieza;
import io.quarkus.mailer.Mail;
import io.quarkus.mailer.MockMailbox;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Email tras la reserva de día para dejar el local limpio, recogido y con las existencias repuestas. */
@QuarkusTest
class RecordatorioLimpiezaTest {

    /** Fecha lejana para no cruzarse con reservas de otros tests. */
    private static final LocalDate HOY = LocalDate.of(2090, 3, 10);

    @Inject
    RecordatoriosLimpieza recordatorios;

    @Inject
    JwtService jwtService;

    @Inject
    MockMailbox mailbox;

    @Inject
    EntityManager em;

    private Integer local;
    private String sufijo;

    @BeforeEach
    void preparar() {
        mailbox.clear();
        sufijo = String.valueOf(System.nanoTime());
        local = QuarkusTransaction.requiringNew().call(() -> ((Number) em.createNativeQuery(
                "INSERT INTO locales (codigo, nombre) VALUES (:c, 'El Cuartelillo') RETURNING id")
            .setParameter("c", "RL-" + sufijo).getSingleResult()).intValue());
    }

    @Test
    void llegaLosDiasIndicadosDespuesDelDiaReservadoYSoloUnaVez() {
        norma("2");
        String ana = reserva("ana", HOY.minusDays(2), false);
        String luis = reserva("luis", HOY.minusDays(1), false);   // le toca mañana
        String eva = reserva("eva", HOY.minusDays(2), true);      // cancelada

        recordatorios.enviarPendientes(HOY);

        List<Mail> aAna = mailbox.getMailsSentTo(ana);
        assertEquals(1, aAna.size());
        assertEquals("Recuerda dejar el local listo", aAna.get(0).getSubject());
        assertTrue(aAna.get(0).getHtml().contains("El Cuartelillo"));
        assertTrue(aAna.get(0).getText().contains("existencias repuestas"));
        assertEquals(0, mailbox.getMailsSentTo(luis).size());
        assertEquals(0, mailbox.getMailsSentTo(eva).size());

        recordatorios.enviarPendientes(HOY);
        assertEquals(1, mailbox.getMailsSentTo(ana).size());
        recordatorios.enviarPendientes(HOY.plusDays(1));
        assertEquals(1, mailbox.getMailsSentTo(luis).size());
    }

    @Test
    void conCeroLlegaElMismoDiaYConMenosUnoNoSeEnvia() {
        norma("0");
        String hoy = reserva("hoy", HOY, false);
        recordatorios.enviarPendientes(HOY);
        assertEquals(1, mailbox.getMailsSentTo(hoy).size());
        assertTrue(mailbox.getMailsSentTo(hoy).get(0).getText().contains("Hoy tienes reservado"));

        norma("-1");
        String nadie = reserva("nadie", HOY.minusDays(1), false);
        recordatorios.enviarPendientes(HOY);
        assertEquals(0, mailbox.getMailsSentTo(nadie).size());
    }

    @Test
    void siSeRetrasaMasDelMargenNoSeEnviaUnoAtrasado() {
        norma("1");
        String tarde = reserva("tarde", HOY.minusDays(5), false);
        String reciente = reserva("reciente", HOY.minusDays(3), false);   // tocaba anteayer: aún dentro del margen
        recordatorios.enviarPendientes(HOY);
        assertEquals(0, mailbox.getMailsSentTo(tarde).size());
        assertEquals(1, mailbox.getMailsSentTo(reciente).size());
    }

    @Test
    void laAdministracionLoEnviaAManoAunqueLaNormaLoDesactive() {
        norma("-1");
        LocalDate hoy = LocalDate.now();
        String reciente = reserva("reciente", hoy.minusDays(3), false);
        String antigua = reserva("antigua", hoy.minusDays(10), false);

        como(jwtService.generarJwt(1, "socio@example.com", local, false, Set.of("reservations.listar"), "t"))
            .post("/api/reservations/day/recordatorio-limpieza").then().statusCode(403);
        String admin = jwtService.generarJwt(1, "admin@example.com", local, false, Set.of("reservations.editar"), "t");
        como(admin).post("/api/reservations/day/recordatorio-limpieza").then().statusCode(200)
            .body("data.enviados", equalTo(1));
        assertEquals(1, mailbox.getMailsSentTo(reciente).size());
        assertEquals(0, mailbox.getMailsSentTo(antigua).size());
        como(admin).post("/api/reservations/day/recordatorio-limpieza").then().statusCode(200)
            .body("data.enviados", equalTo(0));
    }

    private void norma(String valor) {
        QuarkusTransaction.requiringNew().run(() -> em.createNativeQuery("""
                INSERT INTO parametros (local_id, clave, valor, tipo) VALUES (:l, :c, :v, 'integer')
                ON CONFLICT (local_id, clave) DO UPDATE SET valor = EXCLUDED.valor""")
            .setParameter("l", local).setParameter("c", RecordatoriosLimpieza.CLAVE).setParameter("v", valor)
            .executeUpdate());
    }

    /** Crea un socio y su reserva; devuelve su email. */
    private String reserva(String nombre, LocalDate dia, boolean cancelada) {
        String email = nombre + "." + sufijo + "@example.com";
        QuarkusTransaction.requiringNew().run(() -> {
            int usuario = ((Number) em.createNativeQuery("INSERT INTO usuarios (nombre, email, local_id, es_god, activo, "
                    + "fecha_creacion) VALUES (:n, :e, :l, false, true, now()) RETURNING id")
                .setParameter("n", nombre).setParameter("e", email).setParameter("l", local)
                .getSingleResult()).intValue();
            em.createNativeQuery("INSERT INTO reservas_day (usuario_id, local_id, fecha_reserva, confirmada, cancelada, "
                    + "fecha_creacion) VALUES (:u, :l, :d, NOT :c, :c, now())")
                .setParameter("u", usuario).setParameter("l", local).setParameter("d", dia).setParameter("c", cancelada)
                .executeUpdate();
        });
        return email;
    }

    private static io.restassured.specification.RequestSpecification como(String token) {
        return given().header("Authorization", "Bearer " + token);
    }
}
