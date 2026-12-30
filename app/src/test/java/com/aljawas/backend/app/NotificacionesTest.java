package com.aljawas.backend.app;

import com.aljawas.backend.auth.service.JwtService;
import com.aljawas.backend.mesas.service.AvisosMesas;
import com.aljawas.backend.payments.service.AvisosDeuda;
import com.aljawas.backend.payments.service.NotificacionesPago;
import com.aljawas.backend.reservations.service.RecordatoriosLimpieza;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.QuarkusTestProfile;
import io.quarkus.test.junit.TestProfile;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;
import io.restassured.specification.RequestSpecification;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.ByteArrayOutputStream;
import java.math.BigInteger;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.ECPoint;
import java.security.spec.ECPublicKeySpec;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItems;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Notificaciones push de principio a fin contra un servicio de pega: quién las recibe, qué dicen y cuándo no llegan. */
@QuarkusTest
@TestProfile(NotificacionesTest.ConClaves.class)
class NotificacionesTest {

    public static class ConClaves implements QuarkusTestProfile {
        @Override
        public Map<String, String> getConfigOverrides() {
            try (ServerSocket libre = new ServerSocket(0)) {
                Path carpeta = Files.createDirectories(Path.of("target/claves-push-test"));
                KeyPair claves = nuevasClaves();
                Base64.Encoder mime = Base64.getMimeEncoder();
                Files.writeString(carpeta.resolve("push-private.pem"), "-----BEGIN PRIVATE KEY-----\n"
                    + mime.encodeToString(claves.getPrivate().getEncoded()) + "\n-----END PRIVATE KEY-----\n");
                Files.writeString(carpeta.resolve("push-public.pem"), "-----BEGIN PUBLIC KEY-----\n"
                    + mime.encodeToString(claves.getPublic().getEncoded()) + "\n-----END PUBLIC KEY-----\n");
                return Map.of("aljawas.push.claves-dir", carpeta.toString(),
                    "aljawas.push.servicios", "localhost:" + libre.getLocalPort() + ",fcm.googleapis.com,.push.apple.com");
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        }
    }

    private static final Set<String> SOCIO = Set.of("reservations.listar", "reservations.crear", "reservations.cancelar",
        "news.listar", "mesas.listar", "mesas.reservar");
    private static final Set<String> JUNTA = Set.of("reservations.listar", "reservations.crear", "reservations.cancelar",
        "reservations.editar", "reservations.aprobar", "news.listar", "news.crear", "news.editar", "payments.listar",
        "payments.procesar", "mesas.listar", "mesas.reservar", "mesas.gestionar", "menus.crear");
    private static final Base64.Encoder B64 = Base64.getUrlEncoder().withoutPadding();

    /** Un navegador suscrito: sus claves y lo que le va llegando. */
    private record Navegador(String endpoint, KeyPair claves, byte[] auth, BlockingQueue<JsonNode> recibidas) {
        Map<String, Object> suscripcion() {
            return new HashMap<>(Map.of("endpoint", endpoint, "p256dh", B64.encodeToString(punto(claves)),
                "auth", B64.encodeToString(auth)));
        }

        JsonNode espera() throws InterruptedException {
            JsonNode n = recibidas.poll(10, TimeUnit.SECONDS);
            assertNotNull(n, "No ha llegado la notificación");
            return n;
        }

        void nada() throws InterruptedException {
            assertNull(recibidas.poll(400, TimeUnit.MILLISECONDS));
        }
    }

    @Inject
    JwtService jwtService;

    @Inject
    EntityManager em;

    @Inject
    NotificacionesPago pagos;

    @Inject
    AvisosMesas mesas;

    @Inject
    AvisosDeuda deudas;

    @Inject
    RecordatoriosLimpieza limpieza;

    @ConfigProperty(name = "aljawas.push.servicios")
    List<String> servicios;

    private final Map<String, Navegador> navegadores = new HashMap<>();
    private final BlockingQueue<String> autorizaciones = new LinkedBlockingQueue<>();
    private volatile int respuesta = 201;
    private HttpServer servicio;
    private String sufijo;
    private Integer local;
    private Integer socia;
    private Integer junta;
    private Navegador movilSocia;
    private Navegador movilJunta;

    @BeforeEach
    void preparar() throws Exception {
        servicio = HttpServer.create(new InetSocketAddress("localhost", puerto()), 0);
        servicio.createContext("/", x -> {
            try {
                byte[] cuerpo = x.getRequestBody().readAllBytes();
                autorizaciones.add(x.getRequestHeaders().getFirst("Authorization"));
                Navegador n = navegadores.get(x.getRequestURI().getPath());
                n.recibidas().add(new ObjectMapper().readTree(descifrar(cuerpo, n)));
                x.sendResponseHeaders(respuesta, -1);
            } catch (Exception e) {
                x.sendResponseHeaders(500, -1);
            } finally {
                x.close();
            }
        });
        servicio.start();

        sufijo = String.valueOf(System.nanoTime());
        QuarkusTransaction.requiringNew().run(() -> {
            local = id("INSERT INTO locales (codigo, nombre) VALUES ('PUSH-" + sufijo + "', 'Local') RETURNING id");
            socia = usuario("Ana", SOCIO);
            junta = usuario("Tere", JUNTA);
        });
        movilSocia = navegador();
        movilJunta = navegador();
        registrar(socia, SOCIO, movilSocia).statusCode(200);
        registrar(junta, JUNTA, movilJunta).statusCode(200);
    }

    @AfterEach
    void parar() {
        servicio.stop(0);
    }

    @Test
    void reservaPendienteAvisaAQuienApruebaYElResultadoAlSocio() throws Exception {
        LocalDate dia = LocalDate.now().plusDays(3);
        Integer reserva = reservar(dia);
        JsonNode n = movilJunta.espera();
        assertEquals("Reserva por aprobar", n.get("titulo").asText());
        assertTrue(n.get("texto").asText().startsWith("Ana, "));
        assertEquals("/reservas", n.get("ruta").asText());
        movilSocia.nada();

        como(junta, JUNTA).post("/api/reservations/day/" + reserva + "/aprobar").then().statusCode(200);
        assertEquals("Reserva aprobada", movilSocia.espera().get("titulo").asText());

        Integer otra = reservar(dia.plusDays(1));
        movilJunta.espera();
        como(junta, JUNTA).body(Map.of("motivo", "Hay obras")).post("/api/reservations/day/" + otra + "/rechazar")
            .then().statusCode(200);
        assertTrue(movilSocia.espera().get("texto").asText().contains("Hay obras"));

        // Cancelada por otra persona: se le dice. Por ella misma, no
        como(junta, JUNTA).delete("/api/reservations/day/" + reserva).then().statusCode(204);
        assertEquals("Reserva cancelada", movilSocia.espera().get("titulo").asText());
        Integer tercera = reservar(dia);
        como(socia, SOCIO).delete("/api/reservations/day/" + tercera).then().statusCode(204);
        movilSocia.nada();
    }

    @Test
    void tablonAvisaAlPublicarUnaSolaVezYNoAlAutor() throws Exception {
        Integer borrador = noticia("Borrador", false);
        movilSocia.nada();
        como(junta, JUNTA).put("/api/news/" + borrador + "/publish").then().statusCode(200);
        JsonNode n = movilSocia.espera();
        assertEquals("Borrador", n.get("texto").asText());
        assertEquals("/tablon/" + borrador, n.get("ruta").asText());
        como(junta, JUNTA).put("/api/news/" + borrador + "/publish").then().statusCode(200);
        movilSocia.nada();

        noticia("Paella el sábado", true);
        assertEquals("Paella el sábado", movilSocia.espera().get("texto").asText());
        movilJunta.nada();
    }

    @Test
    void tesoreriaRecibeGastosPorRevisarYPagosDelDia() throws Exception {
        Integer gasto = como(socia, SOCIO).body(Map.of("fecha", LocalDate.now().toString(), "concepto", "Hielo", "importe", 12.5))
            .post("/api/tesoreria/mi-cuenta/gastos").then().statusCode(201).extract().path("data.id");
        JsonNode n = movilJunta.espera();
        assertEquals("Gasto por revisar", n.get("titulo").asText());
        assertTrue(n.get("texto").asText().startsWith("Ana: Hielo, 12,50"));
        assertEquals("/pagos/movimientos/" + gasto, n.get("ruta").asText());
        movilSocia.nada();

        LocalDate dia = LocalDate.of(2091, 5, 5);
        QuarkusTransaction.requiringNew().run(() -> {
            Integer categoria = id("INSERT INTO categorias_contables (local_id, nombre, tipo) VALUES (" + local
                + ", 'Suministros', 'GASTO') RETURNING id");
            em.createNativeQuery("INSERT INTO pagos_pendientes (local_id, periodo, fecha, concepto, importe, categoria_id) "
                + "VALUES (" + local + ", '2091-05', DATE '2091-05-05', 'Alquiler', 300, " + categoria + ")").executeUpdate();
        });
        pagos.pagosDeHoy(dia.minusDays(1));
        movilJunta.nada();
        pagos.pagosDeHoy(dia);
        assertTrue(movilJunta.espera().get("texto").asText().startsWith("Alquiler, 300,00"));
        movilSocia.nada();
    }

    @Test
    void cadaDispositivoEligeQueRecibeYSoloSeOfreceLoQueLeToca() throws Exception {
        registrar(socia, SOCIO, movilSocia).body("data.tipo", equalTo(List.of("RESERVAS", "MESAS", "PAGOS", "TABLON")));
        registrar(junta, JUNTA, movilJunta)
            .body("data.tipo", hasItems("RESERVAS", "TABLON", "RESERVAS_POR_APROBAR", "PAGOS_POR_REVISAR"));

        Map<String, Object> sinTablon = movilSocia.suscripcion();
        sinTablon.put("silenciados", List.of("TABLON"));
        put(socia, SOCIO, sinTablon).statusCode(200).body("data.find { it.tipo == 'TABLON' }.activa", equalTo(false));
        // Al abrir la app se registra sin decir nada de los tipos: se conservan
        registrar(socia, SOCIO, movilSocia).body("data.find { it.tipo == 'TABLON' }.activa", equalTo(false))
            .body("data.find { it.tipo == 'RESERVAS' }.activa", equalTo(true));
        noticia("No le llega", true);
        movilSocia.nada();
    }

    @Test
    void elMovilEsDelUltimoQueEntraYDejaDeRecibirAlDarseDeBaja() throws Exception {
        registrar(junta, JUNTA, movilSocia).statusCode(200);
        como(junta, JUNTA).body(Map.of("endpoint", movilJunta.endpoint())).post("/api/notificaciones/dispositivo/baja")
            .then().statusCode(204);
        reservar(LocalDate.now().plusDays(5));
        assertEquals("Reserva por aprobar", movilSocia.espera().get("titulo").asText());
        movilJunta.nada();

        // Nadie puede dar de baja ni probar el de otro
        como(socia, SOCIO).body(Map.of("endpoint", movilSocia.endpoint())).post("/api/notificaciones/dispositivo/baja")
            .then().statusCode(204);
        assertEquals(1, dispositivos(movilSocia));
        como(socia, SOCIO).body(Map.of("endpoint", movilSocia.endpoint())).post("/api/notificaciones/prueba")
            .then().statusCode(503).body("error", equalTo("PUSH_NO_ENVIADO"));
    }

    @Test
    void noLlegaAQuienYaNoTieneAccesoNiAOtroLocal() throws Exception {
        QuarkusTransaction.requiringNew().run(() ->
            em.createNativeQuery("UPDATE usuarios SET activo = false WHERE id = " + socia).executeUpdate());
        noticia("Para los que están", true);
        movilSocia.nada();
        QuarkusTransaction.requiringNew().run(() -> {
            em.createNativeQuery("UPDATE usuarios SET activo = true, local_id = (SELECT MIN(id) FROM locales) WHERE id = " + socia)
                .executeUpdate();
        });
        noticia("De este local", true);
        movilSocia.nada();
    }

    @Test
    void laPruebaVaFirmadaYSeOlvidaElDispositivoQueYaNoExiste() throws Exception {
        String publica = como(socia, SOCIO).get("/api/notificaciones").then().statusCode(200)
            .body("data.disponible", equalTo(true)).extract().path("data.clavePublica");
        autorizaciones.clear();
        probar(204);
        movilSocia.espera();
        comprobarFirma(autorizaciones.poll(5, TimeUnit.SECONDS), publica);

        respuesta = 500; // fallo pasajero: se conserva
        probar(503);
        assertEquals(1, dispositivos(movilSocia));
        respuesta = 410;
        probar(503);
        assertEquals(0, dispositivos(movilSocia));
    }

    @Test
    void soloAceptaDireccionesDeLosServiciosConocidos() {
        for (String mala : List.of("https://malo.example/x", "http://fcm.googleapis.com/x", "https://push.apple.com.malo.example/x",
                "https://localhost/x", "http://localhost:5432/", "https://u:p@fcm.googleapis.com/x", "https://fcm.googleapis.com:8443/x",
                "http://169.254.169.254/", "no es una url")) {
            Map<String, Object> s = movilSocia.suscripcion();
            s.put("endpoint", mala);
            put(socia, SOCIO, s).statusCode(400).body("error", equalTo("SUSCRIPCION_INVALIDA"));
        }
        Map<String, Object> buena = movilSocia.suscripcion();
        buena.put("endpoint", "https://web.push.apple.com/" + sufijo);
        put(socia, SOCIO, buena).statusCode(200);
        buena.put("p256dh", "AAAA");
        put(socia, SOCIO, buena).statusCode(400);
        put(socia, SOCIO, Map.of()).statusCode(400).body("error", equalTo("CAMPO_REQUERIDO"));
        given().get("/api/notificaciones").then().statusCode(401);
    }

    @Test
    void elSocioSabeSiLeApruebanORechazanUnGasto() throws Exception {
        Integer categoria = QuarkusTransaction.requiringNew().call(() -> id("INSERT INTO categorias_contables (local_id, nombre, "
            + "tipo) VALUES (" + local + ", 'Varios', 'GASTO') RETURNING id"));
        Integer hielo = gasto("Hielo");
        movilJunta.espera();
        como(junta, JUNTA).body(Map.of("categoriaId", categoria)).post("/api/tesoreria/movimientos/" + hielo + "/aprobar")
            .then().statusCode(200);
        JsonNode n = movilSocia.espera();
        assertEquals("Gasto aprobado", n.get("titulo").asText());
        assertTrue(n.get("texto").asText().startsWith("Hielo, 12,50"));
        assertTrue(n.get("texto").asText().endsWith("a tu favor."));
        assertEquals("/pagos/movimientos/" + hielo, n.get("ruta").asText());

        Integer otro = gasto("Taxi");
        movilJunta.espera();
        como(junta, JUNTA).body(Map.of("motivo", "Falta el recibo")).post("/api/tesoreria/movimientos/" + otro + "/rechazar")
            .then().statusCode(200);
        n = movilSocia.espera();
        assertEquals("Gasto rechazado", n.get("titulo").asText());
        assertTrue(n.get("texto").asText().endsWith("Motivo: Falta el recibo"));
        movilJunta.nada();
    }

    @Test
    void laDeudaYLaLimpiezaLleganTambienAlMovil() throws Exception {
        como(junta, JUNTA).body(Map.of("fecha", LocalDate.now().toString(), "concepto", "Derrama", "importe", 25,
            "usuarioIds", List.of(socia))).post("/api/tesoreria/cargos").then().statusCode(201);
        deudas.enviarAMano(local, LocalDate.now());
        JsonNode n = movilSocia.espera();
        assertTrue(n.get("titulo").asText().startsWith("Tienes 25,00"));
        assertEquals("/pagos", n.get("ruta").asText());

        QuarkusTransaction.requiringNew().run(() -> em.createNativeQuery("INSERT INTO reservas_day (local_id, usuario_id, "
            + "fecha_reserva) VALUES (" + local + ", " + socia + ", CURRENT_DATE)").executeUpdate());
        limpieza.enviarAhora(local, LocalDate.now());
        n = movilSocia.espera();
        assertEquals("Recuerda dejar el local listo", n.get("titulo").asText());
        limpieza.enviarAhora(local, LocalDate.now());
        movilSocia.nada();
        movilJunta.nada();
    }

    @Test
    void losCambiosDeUnTurnoLleganAQuienTieneMesa() throws Exception {
        Integer[] t = programaConDosTurnos();
        Integer reserva = reservarMesa(socia, SOCIO, t[1], t[3]);
        LocalDate dia = LocalDate.now().plusDays(30);

        // Cambiar solo el nombre no avisa; el día o la hora, sí. Y no a quien lo cambia
        reservarMesa(junta, JUNTA, t[1], t[3]);
        turno(t[1], "Paella", dia, "14:00:00");
        movilSocia.nada();
        turno(t[1], "Paella", dia, "15:00:00");
        JsonNode n = movilSocia.espera();
        assertTrue(n.get("texto").asText().startsWith("Paella pasa al ") && n.get("texto").asText().contains("a las 15:00"));
        assertEquals("/mesas/turno/" + t[1], n.get("ruta").asText());
        turno(t[2], "Cena", dia, "22:00:00"); // ahí no tiene mesa
        movilSocia.nada();

        como(junta, JUNTA).body(Map.of("nombre", "Fiestas", "fechaInicio", dia.plusDays(1).toString()))
            .put("/api/mesas/programas/" + t[0]).then().statusCode(200);
        assertEquals("Cambian las fechas", movilSocia.espera().get("titulo").asText());

        como(junta, JUNTA).delete("/api/mesas/reservas/" + reserva).then().statusCode(200);
        assertEquals("Mesa anulada", movilSocia.espera().get("titulo").asText());
        Integer propia = reservarMesa(socia, SOCIO, t[1], t[3]);
        como(socia, SOCIO).delete("/api/mesas/reservas/" + propia).then().statusCode(200);
        movilSocia.nada();
        movilJunta.nada();
    }

    @Test
    void ultimasHorasParaApuntarseUnaSolaVezYSoloAQuienFalta() throws Exception {
        Integer[] t = programaConDosTurnos(); // comida a las 14:00 y cena a las 21:00; se cierran 24 h antes
        reservarMesa(junta, JUNTA, t[1], t[3]);
        LocalDate cierre = LocalDate.now().plusDays(29);

        mesas.avisarPlazos(cierre.minusDays(1).atTime(19, 25)); // a la comida le toca a las 20:00: a las 9:00 es temprano
        movilSocia.nada();
        mesas.avisarPlazos(cierre.minusDays(1).atTime(20, 25));
        JsonNode n = movilSocia.espera();
        assertEquals("Últimas horas para apuntarte", n.get("titulo").asText());
        assertEquals("Comida: puedes reservar hasta mañana a las 14:00.", n.get("texto").asText());
        movilJunta.nada(); // ya tiene mesa en la comida
        mesas.avisarPlazos(cierre.minusDays(1).atTime(21, 25));
        movilSocia.nada();

        // La cena no tiene platos: no se puede reservar y no se anuncia hasta que los haya
        mesas.avisarPlazos(cierre.atTime(16, 25));
        movilSocia.nada();
        plato(t[2]);
        mesas.avisarPlazos(cierre.atTime(17, 25));
        assertEquals("Cena: puedes reservar hasta hoy a las 21:00.", movilSocia.espera().get("texto").asText());
        assertEquals("Cena: puedes reservar hasta hoy a las 21:00.", movilJunta.espera().get("texto").asText());
    }

    @Test
    void variosTurnosSeAnuncianJuntosYNuncaDeNoche() throws Exception {
        Integer[] t = programaConDosTurnos();
        plato(t[2]);
        turno(t[2], "Cena", LocalDate.now().plusDays(30), "16:00:00"); // cierran con dos horas de diferencia
        reservarMesa(junta, JUNTA, t[1], t[3]);
        LocalDate vispera = LocalDate.now().plusDays(28);
        mesas.avisarPlazos(vispera.atTime(22, 25));
        mesas.avisarPlazos(vispera.plusDays(1).atTime(3, 25));
        movilSocia.nada();
        mesas.avisarPlazos(vispera.plusDays(1).atTime(10, 25));
        assertEquals("Comida (hasta hoy a las 14:00), Cena (hasta hoy a las 16:00).", movilSocia.espera().get("texto").asText());
        assertEquals("Cena: puedes reservar hasta hoy a las 16:00.", movilJunta.espera().get("texto").asText());
        movilSocia.nada();
    }

    // ========== AYUDAS ==========

    private Integer gasto(String concepto) {
        return como(socia, SOCIO).body(Map.of("fecha", LocalDate.now().toString(), "concepto", concepto, "importe", 12.5))
            .post("/api/tesoreria/mi-cuenta/gastos").then().statusCode(201).extract().path("data.id");
    }

    /** Dentro de 30 días: programa, comida (14:00, con un plato), cena (21:00, sin platos) y el plato de la comida. */
    private Integer[] programaConDosTurnos() {
        QuarkusTransaction.requiringNew().run(() -> Map.of("mesas.horas_limite_edicion", 24, "mesas.horas_limite_borrado", 24,
            "mesas.aforo_adultos_por_turno", 40, "mesas.aforo_ninos_por_turno", 20).forEach((clave, valor) ->
            em.createNativeQuery("INSERT INTO parametros (local_id, clave, valor, tipo) VALUES (:l, :c, :v, 'INTEGER')")
                .setParameter("l", local).setParameter("c", clave).setParameter("v", String.valueOf(valor)).executeUpdate()));
        int orden = 1;
        for (Map.Entry<String, String> p : Map.of("Comida", "14:00:00", "Cena", "21:00:00").entrySet()) {
            como(junta, JUNTA).body(Map.of("nombre", p.getKey(), "orden", orden++, "diasDesdeInicio", 0, "horaInicio", p.getValue()))
                .post("/api/mesas/plantillas").then().statusCode(201);
        }
        Integer programa = como(junta, JUNTA).body(Map.of("nombre", "Fiestas", "fechaInicio", LocalDate.now().plusDays(30).toString()))
            .post("/api/mesas/programas").then().statusCode(201).extract().path("data.id");
        List<Integer> turnos = como(junta, JUNTA).get("/api/mesas/programas/" + programa + "/turnos").then().statusCode(200)
            .extract().path("data.id");
        return new Integer[] {programa, turnos.get(0), turnos.get(1), plato(turnos.get(0))};
    }

    private Integer plato(Integer turno) {
        return como(junta, JUNTA).body(Map.of("tipo", "principal", "nombre", "Paella")).post("/api/mesas/turnos/" + turno + "/menu/platos")
            .then().statusCode(201).extract().path("data.id");
    }

    private void turno(Integer id, String nombre, LocalDate dia, String hora) {
        como(junta, JUNTA).body(Map.of("nombre", nombre, "fecha", dia.toString(), "horaInicio", hora)).put("/api/mesas/turnos/" + id)
            .then().statusCode(200);
    }

    private Integer reservarMesa(Integer usuario, Set<String> permisos, Integer turno, Integer plato) {
        return como(usuario, permisos).body(Map.of("comensales", List.of(Map.of("principalId", plato))))
            .post("/api/mesas/turnos/" + turno + "/reservas").then().statusCode(201).extract().path("data.id");
    }

    private void probar(int estado) {
        como(socia, SOCIO).body(Map.of("endpoint", movilSocia.endpoint())).post("/api/notificaciones/prueba")
            .then().statusCode(estado);
    }

    private Integer reservar(LocalDate dia) {
        return como(socia, SOCIO).body(Map.of("fechaReserva", dia.toString())).post("/api/reservations/day")
            .then().statusCode(201).extract().path("data.id");
    }

    private Integer noticia(String titulo, boolean publicar) {
        return como(junta, JUNTA).body(Map.of("titulo", titulo, "contenido", "Texto", "publicar", publicar)).post("/api/news")
            .then().statusCode(201).extract().path("data.id");
    }

    private ValidatableResponse registrar(Integer usuario, Set<String> permisos, Navegador n) {
        return put(usuario, permisos, n.suscripcion());
    }

    private ValidatableResponse put(Integer usuario, Set<String> permisos, Map<String, Object> cuerpo) {
        return como(usuario, permisos).body(cuerpo).put("/api/notificaciones/dispositivo").then();
    }

    private RequestSpecification como(Integer usuario, Set<String> permisos) {
        return given().contentType(ContentType.JSON).header("Authorization", "Bearer "
            + jwtService.generarJwt(usuario, "u" + usuario + "@example.com", local, false, permisos, "test"));
    }

    private int dispositivos(Navegador n) {
        return QuarkusTransaction.requiringNew().call(() -> ((Number) em.createNativeQuery(
            "SELECT COUNT(*) FROM push_dispositivos WHERE endpoint = :e").setParameter("e", n.endpoint()).getSingleResult()).intValue());
    }

    /** Con un perfil y un rol de verdad: a quién avisar se decide con los permisos de la base de datos. */
    private Integer usuario(String nombre, Set<String> permisos) {
        Integer perfil = id("INSERT INTO perfiles (nombre, local_id) VALUES ('" + nombre + sufijo + "', " + local + ") RETURNING id");
        Integer rol = id("INSERT INTO roles (nombre, local_id, activo) VALUES ('" + nombre + sufijo + "', " + local
            + ", true) RETURNING id");
        em.createNativeQuery("INSERT INTO perfiles_roles (perfil_id, rol_id) VALUES (" + perfil + ", " + rol + ")").executeUpdate();
        em.createNativeQuery("INSERT INTO roles_permisos (rol_id, permiso_id) SELECT " + rol
            + ", id FROM permisos WHERE codigo IN (:p)").setParameter("p", permisos).executeUpdate();
        return id("INSERT INTO usuarios (nombre, email, local_id, perfil_id, es_god, activo, fecha_creacion) VALUES ('" + nombre
            + "', '" + nombre + sufijo + "@example.com', " + local + ", " + perfil + ", false, true, now()) RETURNING id");
    }

    private Integer id(String sql) {
        return ((Number) em.createNativeQuery(sql).getSingleResult()).intValue();
    }

    private int puerto() {
        return Integer.parseInt(servicios.get(0).split(":")[1]);
    }

    private Navegador navegador() throws Exception {
        String ruta = "/" + sufijo + "-" + navegadores.size();
        byte[] auth = new byte[16];
        auth[0] = (byte) navegadores.size();
        Navegador n = new Navegador("http://localhost:" + puerto() + ruta, nuevasClaves(), auth, new LinkedBlockingQueue<>());
        navegadores.put(ruta, n);
        return n;
    }

    static KeyPair nuevasClaves() throws Exception {
        KeyPairGenerator g = KeyPairGenerator.getInstance("EC");
        g.initialize(new ECGenParameterSpec("secp256r1"));
        return g.generateKeyPair();
    }

    private static byte[] punto(KeyPair claves) {
        ECPoint w = ((ECPublicKey) claves.getPublic()).getW();
        byte[] r = new byte[65];
        r[0] = 4;
        for (int i = 0; i < 2; i++) {
            byte[] b = (i == 0 ? w.getAffineX() : w.getAffineY()).toByteArray();
            int largo = Math.min(32, b.length);
            System.arraycopy(b, b.length - largo, r, 33 + i * 32 - largo, largo);
        }
        return r;
    }

    private static ECPublicKey clave(byte[] punto) throws Exception {
        return (ECPublicKey) KeyFactory.getInstance("EC").generatePublic(new ECPublicKeySpec(new ECPoint(
            new BigInteger(1, Arrays.copyOfRange(punto, 1, 33)), new BigInteger(1, Arrays.copyOfRange(punto, 33, 65))),
            ((ECPublicKey) nuevasClaves().getPublic()).getParams()));
    }

    private void comprobarFirma(String cabecera, String publica) throws Exception {
        assertTrue(cabecera.startsWith("vapid t=") && cabecera.endsWith(", k=" + publica), cabecera);
        String[] jwt = cabecera.substring(8, cabecera.indexOf(',')).split("\\.");
        Signature firma = Signature.getInstance("SHA256withECDSAinP1363Format");
        firma.initVerify(clave(Base64.getUrlDecoder().decode(publica)));
        firma.update((jwt[0] + "." + jwt[1]).getBytes(StandardCharsets.US_ASCII));
        assertTrue(firma.verify(Base64.getUrlDecoder().decode(jwt[2])));
        JsonNode datos = new ObjectMapper().readTree(Base64.getUrlDecoder().decode(jwt[1]));
        assertEquals("http://localhost:" + puerto(), datos.get("aud").asText());
    }

    /** Lo que hace el navegador al recibirla (RFC 8291). */
    private static byte[] descifrar(byte[] c, Navegador n) throws Exception {
        byte[] sal = Arrays.copyOf(c, 16);
        byte[] servidor = Arrays.copyOfRange(c, 21, 86);
        KeyAgreement acuerdo = KeyAgreement.getInstance("ECDH");
        acuerdo.init(n.claves().getPrivate());
        acuerdo.doPhase(clave(servidor), true);
        ByteArrayOutputStream info = new ByteArrayOutputStream();
        info.writeBytes("WebPush: info\0".getBytes(StandardCharsets.US_ASCII));
        info.writeBytes(punto(n.claves()));
        info.writeBytes(servidor);
        byte[] prk = hmac(sal, hkdf(hmac(n.auth(), acuerdo.generateSecret()), info.toByteArray()));
        Cipher aes = Cipher.getInstance("AES/GCM/NoPadding");
        aes.init(Cipher.DECRYPT_MODE, new SecretKeySpec(Arrays.copyOf(
                hkdf(prk, "Content-Encoding: aes128gcm\0".getBytes(StandardCharsets.US_ASCII)), 16), "AES"),
            new GCMParameterSpec(128, Arrays.copyOf(hkdf(prk, "Content-Encoding: nonce\0".getBytes(StandardCharsets.US_ASCII)), 12)));
        byte[] claro = aes.doFinal(c, 86, c.length - 86);
        return Arrays.copyOf(claro, claro.length - 1);
    }

    private static byte[] hkdf(byte[] prk, byte[] info) throws Exception {
        byte[] conContador = Arrays.copyOf(info, info.length + 1);
        conContador[info.length] = 1;
        return hmac(prk, conContador);
    }

    private static byte[] hmac(byte[] clave, byte[] datos) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(clave, "HmacSHA256"));
        return mac.doFinal(datos);
    }
}
