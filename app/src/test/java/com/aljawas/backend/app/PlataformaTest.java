package com.aljawas.backend.app;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.aljawas.backend.auth.service.CuentaGod;
import com.aljawas.backend.auth.service.JwtService;
import com.aljawas.backend.payments.service.CuotasService;
import com.aljawas.backend.shared.security.PasswordHasher;
import io.quarkus.mailer.MockMailbox;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.path.json.JsonPath;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Administración de la plataforma: qué puede hacer el god y, sobre todo, a qué no puede acceder. */
@QuarkusTest
class PlataformaTest {

    private static final String CLAVE = "contrasena-segura-1";

    /** Todo lo que el god puede llamar. Al abrirle algo nuevo, revisar que no enseñe datos de los socios. */
    private static final Set<String> ABIERTO_AL_GOD = Set.of(
        "DELETE /api/locales/{id}", "DELETE /api/parametros/{clave}", "DELETE /api/plataforma/ajustes/{clave}",
        "DELETE /api/plataforma/aviso", "GET /api/plataforma/aviso/programacion", "PUT /api/plataforma/aviso",
        "DELETE /api/plataforma/parametros/{clave}", "GET /api/auth/me", "GET /api/locales", "GET /api/locales/{id}",
        "GET /api/locales/{id}/administrador", "GET /api/parametros", "GET /api/parametros/{clave}", "GET /api/perfiles",
        "GET /api/plataforma/ajustes", "GET /api/plataforma/auditoria", "GET /api/plataforma/parametros",
        "GET /api/plataforma/resumen", "GET /api/roles", "GET /api/roles/capacidades", "GET /api/users/me",
        "POST /api/auth/logout", "POST /api/locales", "POST /api/locales/{id}/reactivar", "POST /api/parametros",
        "POST /api/plataforma/correo-prueba", "PUT /api/auth/password", "PUT /api/locales/{id}",
        "PUT /api/locales/{id}/administrador", "PUT /api/parametros/{clave}", "PUT /api/plataforma/ajustes/{clave}",
        "PUT /api/plataforma/parametros/{clave}", "PUT /api/users/me");

    @Inject
    JwtService jwtService;

    @Inject
    EntityManager em;

    @Inject
    MockMailbox buzon;

    @Inject
    CuentaGod cuentaGod;

    @Inject
    CuotasService cuotas;

    private Integer idGod;
    private String sufijo;

    @BeforeEach
    void preparar() {
        buzon.clear();
        sufijo = String.valueOf(System.nanoTime());
        idGod = QuarkusTransaction.requiringNew().call(() -> ((Number) em.createNativeQuery(
            "SELECT id FROM usuarios WHERE es_god ORDER BY id LIMIT 1").getSingleResult()).intValue());
    }

    // ========== ACCESO ==========

    /** Recorre todo el contrato: lo que no está en la lista responde 403 al god, exista o no el recurso. */
    @Test
    void elGodSoloEntraEnLoExpresamenteAbierto() {
        JsonPath spec = given().get("/openapi.json").jsonPath();
        Map<String, Map<String, Map<String, Object>>> rutas = spec.getMap("paths");
        Set<String> cerrados = new TreeSet<>();
        Set<String> abiertos = new TreeSet<>();
        rutas.forEach((ruta, item) -> item.forEach((metodo, operacion) -> {
            if (!operacion.containsKey("security")) {
                return;
            }
            String nombre = metodo.toUpperCase() + " " + ruta;
            if (ABIERTO_AL_GOD.contains(nombre)) {
                abiertos.add(nombre);
                return;
            }
            Map<?, ?> cuerpo = (Map<?, ?>) operacion.get("requestBody");
            RequestSpecification peticion = given().header("Authorization", "Bearer " + god());
            if (cuerpo != null && cuerpo.toString().contains("multipart/form-data")) {
                peticion.multiPart("archivo", "x.txt", new byte[] {1});
            } else if (!metodo.equals("get")) {
                peticion.contentType(ContentType.JSON).body("{}");
            }
            String url = ruta.replaceAll("\\{fecha}", "2030-01-01").replaceAll("\\{[^}]+}", "1");
            Response r = peticion.request(metodo.toUpperCase(), url);
            assertEquals(403, r.statusCode(), "El god no debe poder: " + nombre);
            cerrados.add(nombre);
        }));
        assertEquals(new TreeSet<>(ABIERTO_AL_GOD), abiertos);
        assertTrue(cerrados.contains("GET /api/users") && cerrados.contains("GET /api/tesoreria/movimientos")
            && cerrados.contains("GET /api/adjuntos/{id}") && cerrados.contains("GET /api/reservations/day"));
    }

    @Test
    void unAdministradorDeLocalNoAdministraLaPlataforma() {
        String admin = jwtService.generarJwt(1, "a@example.com", 1, false,
            Set.of("admin.parametros", "admin.perfiles", "admin.usuarios"), "t");
        for (String ruta : List.of("resumen", "ajustes", "parametros", "auditoria")) {
            como(admin).get("/api/plataforma/" + ruta).then().statusCode(403);
        }
        como(admin).body(Map.of("valor", "3")).put("/api/plataforma/ajustes/aljawas.avisos.hora").then().statusCode(403);
        como(admin).get("/api/locales/1/administrador").then().statusCode(403);
        como(admin).post("/api/locales/1/reactivar").then().statusCode(403);
        given().get("/api/plataforma/resumen").then().statusCode(401);
    }

    // ========== LOCALES ==========

    @Test
    void creaUnLocalConSuAdministradorQueEntraPorElEnlace() {
        String email = "junta" + sufijo + "@example.com";
        Integer local = como(god()).body(Map.of("codigo", "PL-" + sufijo, "nombre", "Peña nueva",
                "administrador", Map.of("nombre", "Marta", "email", email)))
            .post("/api/locales").then().statusCode(201)
            .body("data.zonaHoraria", equalTo("Europe/Madrid")).body("data.moneda", equalTo("EUR"))
            .extract().path("data.id");
        administrador(local, "PENDIENTE");

        ponerContrasena(email);
        String token = entrar(email).then().statusCode(200).extract().path("data.access_token");
        como(token).get("/api/auth/me").then().body("data.permissions", hasItems("admin.perfiles", "admin.usuarios"))
            .body("data.local_id", equalTo(local));
        administrador(local, "ACTIVO");

        // Con el local en marcha, el god ya no puede nombrarse administrador para ver sus datos
        como(god()).body(Map.of("nombre", "Yo", "email", "yo" + sufijo + "@example.com"))
            .put("/api/locales/" + local + "/administrador")
            .then().statusCode(409).body("error", equalTo("LOCAL_CON_ADMINISTRADOR"));
    }

    /** La única excepción a que el god no vea datos de socios: si esto falla, es que se ha ampliado. */
    @Test
    void deQuienAdministraSoloVeNombreYEmailYDeLosDemasNada() {
        Integer local = crearLocal();
        como(god()).get("/api/locales/" + local + "/administrador").then().statusCode(200)
            .body("data.administradores", equalTo(List.of()));
        String email = "marta" + sufijo + "@example.com";
        invitar(local, email).then().statusCode(200).body("data.administradores",
            equalTo(List.of(Map.of("nombre", "Marta", "email", email, "conAcceso", false))));

        ponerContrasena(email);
        String admin = entrar(email).then().statusCode(200).extract().path("data.access_token");
        Integer perfilSocio = como(admin).get("/api/perfiles").then().statusCode(200)
            .extract().path("data.find { !it.funciones.contains('administrador') }.id");
        como(admin).body(Map.of("nombre", "Luis", "email", "luis" + sufijo + "@example.com", "perfilId", perfilSocio))
            .post("/api/users").then().statusCode(201);

        como(god()).get("/api/locales/" + local + "/administrador").then().statusCode(200)
            .body("data", equalTo(Map.of("estado", "ACTIVO", "administradores",
                List.of(Map.of("nombre", "Marta", "email", email, "conAcceso", true)))));
        como(god()).get("/api/users").then().statusCode(403);
        como(admin).get("/api/locales/" + local + "/administrador").then().statusCode(403);
    }

    @Test
    void unLocalNoSePuedeQuedarSinQuienLoAdministre() {
        Integer local = crearLocal();
        String email = "marta" + sufijo + "@example.com";
        invitar(local, email).then().statusCode(200);
        ponerContrasena(email);
        String marta = entrar(email).then().statusCode(200).extract().path("data.access_token");
        Integer idMarta = como(marta).get("/api/auth/me").then().extract().path("data.usuario_id");
        Integer perfilAdmin = como(marta).get("/api/perfiles").then().extract()
            .path("data.find { it.funciones.contains('administrador') }.id");
        Integer perfilSocio = como(marta).get("/api/perfiles").then().extract()
            .path("data.find { !it.funciones.contains('administrador') }.id");
        // Quien puede dar de baja sin administrar
        String secretaria = jwtService.generarJwt(1, "s@example.com", local, false, Set.of("users.eliminar"), "t");

        String email2 = "pepa" + sufijo + "@example.com";
        Integer idPepa = como(marta).body(Map.of("nombre", "Pepa", "email", email2, "perfilId", perfilAdmin))
            .post("/api/users").then().statusCode(201).extract().path("data.id");
        // Pepa aún no ha entrado: no cuenta
        como(marta).body(Map.of("perfilId", perfilSocio)).put("/api/users/" + idMarta)
            .then().statusCode(409).body("error", equalTo("ULTIMO_ADMINISTRADOR"));
        como(marta).body(Map.of("bloqueado", true)).put("/api/users/" + idMarta)
            .then().statusCode(409).body("error", equalTo("ULTIMO_ADMINISTRADOR"));
        como(secretaria).delete("/api/users/" + idMarta)
            .then().statusCode(409).body("error", equalTo("ULTIMO_ADMINISTRADOR"));
        como(marta).body(Map.of("nombre", "Marta R.")).put("/api/users/" + idMarta).then().statusCode(200);
        administrador(local, "ACTIVO");

        ponerContrasena(email2);
        String pepa = entrar(email2).then().statusCode(200).extract().path("data.access_token");
        como(pepa).delete("/api/users/" + idMarta).then().statusCode(200);
        como(god()).get("/api/locales/" + local + "/administrador").then()
            .body("data.administradores.email", equalTo(List.of(email2)));
        como(pepa).body(Map.of("perfilId", perfilSocio)).put("/api/users/" + idPepa)
            .then().statusCode(409).body("error", equalTo("ULTIMO_ADMINISTRADOR"));
    }

    @Test
    void unaInvitacionMalDirigidaSeCorrigeYLaAnteriorDejaDeValer() {
        String malo = "malo" + sufijo + "@example.com";
        String bueno = "bueno" + sufijo + "@example.com";
        Integer local = crearLocal();
        administrador(local, "SIN_ADMINISTRADOR");
        invitar(local, malo).then().statusCode(200).body("data.estado", equalTo("PENDIENTE"));
        String enlaceMalo = token(malo);
        invitar(local, malo).then().statusCode(200);
        assertEquals(2, buzon.getMailsSentTo(malo).size());
        enlaceMalo = token(malo);

        invitar(local, bueno).then().statusCode(200);
        given().contentType(ContentType.JSON).body(Map.of("token", enlaceMalo, "password_nueva", CLAVE))
            .post("/api/auth/restablecer-contrasena").then().statusCode(400);
        ponerContrasena(bueno);
        entrar(bueno).then().statusCode(200);
        como(god()).body(Map.of("nombre", "X", "email", "no-es-email")).put("/api/locales/" + local + "/administrador")
            .then().statusCode(400).body("error", equalTo("DATOS_INVALIDOS"));
        como(god()).body(Map.of("nombre", "X", "email", "x@example.com")).put("/api/locales/99999999/administrador")
            .then().statusCode(404);
    }

    @Test
    void siElAdministradorInvitadoNoValeNoSeCreaElLocal() {
        String codigo = "PL-" + sufijo;
        como(god()).body(Map.of("codigo", codigo, "nombre", "Peña",
                "administrador", Map.of("nombre", "Ya existe", "email", "admin@aljawas.local")))
            .post("/api/locales").then().statusCode(409).body("error", equalTo("USUARIO_DUPLICADO"));
        como(god()).get("/api/locales").then().body("data.codigo", not(hasItem(codigo)));
    }

    @Test
    void unLocalDesactivadoNoDejaEntrarNiGeneraCuotasHastaReactivarlo() {
        String email = "baja" + sufijo + "@example.com";
        Integer local = crearLocal();
        invitar(local, email).then().statusCode(200);
        ponerContrasena(email);
        String refresco = entrar(email).then().statusCode(200).extract().path("data.refresh_token");
        como(god()).body(Map.of("valor", "10")).put("/api/parametros/tesoreria.cuota_mensual?localId=" + local)
            .then().statusCode(200);
        assertTrue(cuotas.localesConCuota().contains(local));

        como(god()).delete("/api/locales/" + local).then().statusCode(200);
        entrar(email).then().statusCode(403).body("error", equalTo("LOCAL_DESACTIVADO"));
        given().contentType(ContentType.JSON).body(Map.of("refresh_token", refresco, "dispositivo_id", "d" + sufijo))
            .post("/api/auth/refresh").then().statusCode(401);
        assertFalse(cuotas.localesConCuota().contains(local));

        como(god()).post("/api/locales/" + local + "/reactivar").then().statusCode(200).body("data.activo", equalTo(true));
        entrar(email).then().statusCode(200);
        assertTrue(cuotas.localesConCuota().contains(local));
    }

    @Test
    void editarUnLocalSinIndicarLaZonaNoLaBorra() {
        Integer local = crearLocal();
        como(god()).body(Map.of("nombre", "Otro", "zonaHoraria", "Atlantic/Canary")).put("/api/locales/" + local)
            .then().statusCode(200);
        como(god()).body(Map.of("nombre", "Otro más")).put("/api/locales/" + local)
            .then().statusCode(200).body("data.zonaHoraria", equalTo("Atlantic/Canary"));
        como(god()).body(Map.of("nombre", "Otro", "zonaHoraria", "Marte/Base")).put("/api/locales/" + local)
            .then().statusCode(400).body("error", equalTo("ZONA_HORARIA_INVALIDA"));
    }

    // ========== CONFIGURACIÓN ==========

    @Test
    void unAjusteValeAlMomentoYSePuedeRestaurar() {
        String ruta = "/api/plataforma/ajustes/aljawas.auth.max-intentos-fallidos";
        String email = "intentos" + sufijo + "@example.com";
        crearSocio(email);
        try {
            como(god()).body(Map.of("valor", " 3 ")).put(ruta).then().statusCode(200)
                .body("data.valor", equalTo("3")).body("data.valorDeFabrica", equalTo("5"))
                .body("data.modificado", equalTo(true));
            for (int i = 0; i < 3; i++) {
                entrar(email, "incorrecta").then().statusCode(401);
            }
            entrar(email).then().statusCode(401);
        } finally {
            como(god()).delete(ruta).then().statusCode(200).body("data.valor", equalTo("5"))
                .body("data.modificado", equalTo(false));
        }
    }

    @Test
    void unAjusteFueraDeRangoODesconocidoSeRechaza() {
        for (String valor : List.of("0", "21", "abc", "")) {
            como(god()).body(Map.of("valor", valor)).put("/api/plataforma/ajustes/aljawas.auth.max-intentos-fallidos")
                .then().statusCode(400).body("error", equalTo("VALOR_INVALIDO"));
        }
        como(god()).body(Map.of("valor", "si")).put("/api/plataforma/ajustes/aljawas.avisos.activos")
            .then().statusCode(400);
        como(god()).body(Map.of("valor", "x")).put("/api/plataforma/ajustes/quarkus.datasource.password")
            .then().statusCode(404);
        como(god()).get("/api/plataforma/ajustes").then().statusCode(200)
            .body("data.modificado", not(hasItem(true))).body("data.clave", hasItem("aljawas.sesion.dias-inactividad"));
    }

    @Test
    void elAvisoGeneralLoVeCualquiera() {
        given().get("/api/plataforma/aviso").then().statusCode(200).body("data.texto", equalTo(""));
        como(god()).body(Map.of("valor", "Corte el domingo")).put("/api/plataforma/ajustes/aljawas.plataforma.aviso")
            .then().statusCode(200);
        given().get("/api/plataforma/aviso").then().body("data.texto", equalTo("Corte el domingo"));
        como(god()).delete("/api/plataforma/ajustes/aljawas.plataforma.aviso").then().statusCode(200);
    }

    @Test
    void elMensajeSePuedeProgramarYCaduca() {
        LocalDateTime ahora = LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES);
        String aviso = "/api/plataforma/aviso";
        String ajuste = "/api/plataforma/ajustes/aljawas.plataforma.aviso";
        try {
            // Programado: el god lo ve, los demás todavía no
            como(god()).body(Map.of("texto", " Mañana corte ", "desde", ahora.plusDays(1).toString(), "horas", 3)).put(aviso)
                .then().statusCode(200).body("data.estado", equalTo("PROGRAMADO")).body("data.texto", equalTo("Mañana corte"))
                .body("data.hasta", startsWith(ahora.plusDays(1).atZone(ZoneId.systemDefault()).plusHours(3)
                    .toLocalDateTime().toString()));
            given().get(aviso).then().body("data.texto", equalTo(""));

            // Sin fecha se ve ya; sin horas no caduca
            como(god()).body(Map.of("texto", "Versión nueva")).put(aviso).then().statusCode(200)
                .body("data.estado", equalTo("VISIBLE")).body("data.hasta", nullValue()).body("data.horas", nullValue());
            given().get(aviso).then().body("data.texto", equalTo("Versión nueva"));

            // Corregir uno que ya se ve conserva su fecha; pasadas las horas deja de verse
            como(god()).body(Map.of("texto", "Corregido", "desde", ahora.minusHours(2).toString(), "horas", 5)).put(aviso)
                .then().statusCode(200).body("data.estado", equalTo("VISIBLE"));
            QuarkusTransaction.requiringNew().run(() -> em.createNativeQuery(
                "UPDATE ajustes_plataforma SET valor = '1' WHERE clave = 'aljawas.plataforma.aviso.horas'").executeUpdate());
            como(god()).get(aviso + "/programacion").then().body("data.estado", equalTo("CADUCADO"))
                .body("data.texto", equalTo("Corregido"));
            given().get(aviso).then().body("data.texto", equalTo(""));

            // El frontend anterior lo guarda como un ajuste: se ve ya, sin la caducidad del de antes
            como(god()).body(Map.of("valor", "A la antigua")).put(ajuste).then().statusCode(200);
            given().get(aviso).then().body("data.texto", equalTo("A la antigua"));

            como(god()).get("/api/plataforma/ajustes").then().body("data.clave", not(hasItem(startsWith("aljawas.plataforma.aviso."))));
            como(god()).delete(aviso).then().statusCode(204);
            como(god()).get(aviso + "/programacion").then().body("data.estado", equalTo("SIN_MENSAJE"));
            como(god()).get("/api/plataforma/auditoria").then().body("data[0].ruta", equalTo(aviso))
                .body("data[0].antes", equalTo("A la antigua"));
        } finally {
            como(god()).delete(aviso);
        }
    }

    @Test
    void unMensajeMalPuestoSeRechazaSinTocarElAnterior() {
        String aviso = "/api/plataforma/aviso";
        String hace2h = LocalDateTime.now().minusHours(2).toString();
        como(god()).body(Map.of("texto", "  ")).put(aviso).then().statusCode(400).body("error", equalTo("CAMPO_REQUERIDO"));
        como(god()).body(Map.of("texto", "x".repeat(501))).put(aviso).then().statusCode(400).body("error", equalTo("VALOR_INVALIDO"));
        como(god()).body(Map.of("texto", "Hola", "horas", 0)).put(aviso).then().statusCode(400).body("error", equalTo("VALOR_INVALIDO"));
        como(god()).body(Map.of("texto", "Hola", "desde", hace2h, "horas", 1)).put(aviso)
            .then().statusCode(400).body("error", equalTo("FECHA_INVALIDA"));
        como(god()).get(aviso + "/programacion").then().body("data.estado", equalTo("SIN_MENSAJE"));
        String socio = jwtService.generarJwt(idGod, "s@x.es", 1, false, Set.of("news.admin"), "t");
        como(socio).body(Map.of("texto", "Hola")).put(aviso).then().statusCode(403);
        given().get(aviso + "/programacion").then().statusCode(401);
    }

    @Test
    void losParametrosComunesValenParaLosLocalesNuevosYSiSePideParaTodos() {
        String clave = "mesas.horas_limite_borrado";
        String comun = "/api/plataforma/parametros/" + clave;
        Integer existente = crearLocal();
        try {
            como(god()).body(Map.of("valor", "36")).put(comun).then().statusCode(200)
                .body("data.valor", equalTo("36")).body("data.valorDeFabrica", equalTo("24"));
            sufijo += "b";
            valorEn(crearLocal(), clave, "36");
            valorEn(existente, clave, "24");
            como(god()).body(Map.of("valor", "48", "aplicarATodos", true)).put(comun).then().statusCode(200);
            valorEn(existente, clave, "48");
        } finally {
            como(god()).body(Map.of("valor", "24", "aplicarATodos", true)).put(comun).then().statusCode(200);
            como(god()).delete(comun).then().statusCode(200).body("data.modificado", equalTo(false));
        }
        como(god()).body(Map.of("valor", "mucho")).put(comun).then().statusCode(400).body("error", equalTo("VALOR_INVALIDO"));
        como(god()).body(Map.of("valor", "1")).put("/api/plataforma/parametros/no.existe").then().statusCode(404);
        como(god()).body(Map.of("valor", "20", "aplicarATodos", true))
            .put("/api/plataforma/parametros/tesoreria.cuota_mensual")
            .then().statusCode(409).body("error", equalTo("PARAMETRO_DE_CADA_LOCAL"));
    }

    // ========== SEGUIMIENTO ==========

    @Test
    void elResumenDaTotalesSinDatosDeSocios() {
        String email = "secreto" + sufijo + "@example.com";
        Integer local = crearLocal();
        invitar(local, email).then().statusCode(200);
        String cuerpo = como(god()).get("/api/plataforma/resumen").then().statusCode(200)
            .body("data.migracion", equalTo("51")).body("data.tamanoBaseDatos", greaterThan(0))
            .body("data.locales.find { it.localId == " + local + " }.socios", equalTo(1))
            .body("data.locales.find { it.localId == " + local + " }.administrador", equalTo("PENDIENTE"))
            .extract().asString();
        assertFalse(cuerpo.contains(email));
    }

    @Test
    void quedaRegistroDeLosCambiosSinDatosPersonales() {
        String email = "auditado" + sufijo + "@example.com";
        Integer local = crearLocal();
        invitar(local, email).then().statusCode(200);
        como(god()).body(Map.of("valor", "12")).put("/api/parametros/mesas.horas_limite_edicion?localId=" + local)
            .then().statusCode(200);
        como(god()).body(Map.of("valor", "nada")).put("/api/parametros/mesas.horas_limite_edicion?localId=" + local)
            .then().statusCode(400);

        String cuerpo = como(god()).get("/api/plataforma/auditoria?pageSize=3").then().statusCode(200)
            .body("data[0].ruta", equalTo("/api/parametros/mesas.horas_limite_edicion"))
            .body("data[0].accion", equalTo("PUT")).body("data[0].localId", equalTo(local))
            .body("data[0].antes", equalTo("24")).body("data[0].despues", equalTo("12"))
            .body("data[1].ruta", equalTo("/api/locales/" + local + "/administrador"))
            .body("data[1].localNombre", equalTo("Peña plataforma"))
            .body("data[2].despues", equalTo("PL-" + sufijo))
            .extract().asString();
        assertFalse(cuerpo.contains(email));
    }

    @Test
    void laPruebaDeCorreoLlegaAlPropioGod() {
        como(god()).post("/api/plataforma/correo-prueba").then().statusCode(204);
        assertEquals(1, buzon.getMailsSentTo("god@aljawas.local").size());
    }

    @Test
    void laCuentaGodRecibeUnEmailRealYEntraConElEnlaceDeRecuperacion() {
        String email = "plataforma" + sufijo + "@example.com";
        String socio = "socio" + sufijo + "@example.com";
        crearSocio(socio);
        assertFalse(cuentaGod.asignarEmail(socio), "No se queda con el email de un socio");
        assertFalse(cuentaGod.asignarEmail("no-es-email"));
        try {
            assertTrue(cuentaGod.asignarEmail(email.toUpperCase()));
            assertFalse(cuentaGod.asignarEmail(email), "Repetirlo en cada arranque no cambia nada");
            given().contentType(ContentType.JSON).body(Map.of("email", email)).post("/api/auth/recuperar-contrasena")
                .then().statusCode(204);
            ponerContrasena(email);
            String token = entrar(email).then().statusCode(200).body("data.es_god", equalTo(true))
                .extract().path("data.access_token");
            como(token).get("/api/plataforma/resumen").then().statusCode(200);
            como(token).get("/api/users/me").then().statusCode(200);
            como(token).post("/api/auth/logout").then().statusCode(204);
        } finally {
            cuentaGod.asignarEmail("god@aljawas.local");
        }
    }

    // ========== AUXILIARES ==========

    private Integer crearLocal() {
        return como(god()).body(Map.of("codigo", "PL-" + sufijo, "nombre", "Peña plataforma"))
            .post("/api/locales").then().statusCode(201).extract().path("data.id");
    }

    private Response invitar(Integer local, String email) {
        return como(god()).body(Map.of("nombre", "Marta", "email", email)).put("/api/locales/" + local + "/administrador");
    }

    private void administrador(Integer local, String estado) {
        como(god()).get("/api/locales/" + local + "/administrador").then().statusCode(200).body("data.estado", equalTo(estado));
    }

    private void valorEn(Integer local, String clave, String valor) {
        como(god()).get("/api/parametros/" + clave + "?localId=" + local).then().statusCode(200).body("data.valor", equalTo(valor));
    }

    /** Token del último enlace enviado a ese email. */
    private String token(String email) {
        return buzon.getMailsSentTo(email).getLast().getText().replaceAll("(?s).*token=(\\S+).*", "$1");
    }

    private void ponerContrasena(String email) {
        given().contentType(ContentType.JSON).body(Map.of("token", token(email), "password_nueva", CLAVE))
            .post("/api/auth/restablecer-contrasena").then().statusCode(204);
    }

    private Response entrar(String email) {
        return entrar(email, CLAVE);
    }

    private Response entrar(String email, String clave) {
        return given().contentType(ContentType.JSON)
            .body(Map.of("email", email, "password", clave, "dispositivo_id", "d" + sufijo)).post("/api/auth/login");
    }

    private void crearSocio(String email) {
        QuarkusTransaction.requiringNew().run(() -> em.createNativeQuery("INSERT INTO usuarios (nombre, email, local_id, "
                + "es_god, activo, contrasena_hash, fecha_creacion) VALUES ('Socio', :e, 1, false, true, :h, now())")
            .setParameter("e", email).setParameter("h", PasswordHasher.hash(CLAVE)).executeUpdate());
    }

    private String god() {
        return jwtService.generarJwt(idGod, "god@aljawas.local", null, true, Set.of(), "t");
    }

    private static RequestSpecification como(String token) {
        return given().header("Authorization", "Bearer " + token).contentType(ContentType.JSON);
    }
}
