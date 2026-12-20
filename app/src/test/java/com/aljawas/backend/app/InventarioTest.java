package com.aljawas.backend.app;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.aljawas.backend.auth.service.JwtService;
import com.aljawas.backend.reservations.service.RecordatoriosLimpieza;
import io.quarkus.mailer.Mail;
import io.quarkus.mailer.MockMailbox;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Inventario: lo gastado se carga al socio a precio de ese momento; reponerlo anula el cargo del mismo producto y lo
 * repuesto de más solo suma existencias.
 */
@QuarkusTest
class InventarioTest {

    private static final Set<String> GESTOR = Set.of("inventario.usar", "inventario.gestionar", "payments.listar",
        "payments.procesar");
    private static final Set<String> SOCIO = Set.of("inventario.usar");

    @Inject
    JwtService jwtService;

    @Inject
    EntityManager em;

    @Inject
    RecordatoriosLimpieza recordatorios;

    @Inject
    MockMailbox mailbox;

    private Integer local;
    private Integer ruben;
    private Integer tere;
    private String sufijo;

    @BeforeEach
    void preparar() {
        sufijo = String.valueOf(System.nanoTime());
        local = como(god()).body(Map.of("codigo", "INV-" + sufijo, "nombre", "Local inventario"))
            .post("/api/locales").then().statusCode(201).extract().path("data.id");
        QuarkusTransaction.requiringNew().run(() -> {
            ruben = crearUsuario("ruben" + sufijo);
            tere = crearUsuario("tere" + sufijo);
        });
    }

    @Test
    void loGastadoSeCargaYAlReponerloSeAnula() {
        Integer ron = producto("Botella de ron", 10, 5);

        // Gasta 2: bajan las existencias y se le cargan 20 €
        Integer consumo = como(socio()).body(Map.of("cantidad", 2)).post(ruta(ron, "consumir")).then().statusCode(200)
            .body("data.tipo", equalTo("CONSUMO"))
            .body("data.stockResultante", equalTo(3))
            .body("data.importePendiente", equalTo(20.0f))
            .body("data.deshacible", equalTo(true))
            .extract().path("data.id");
        assertEquals(20.0f, saldo(ruben));
        como(socio()).get("/api/inventario/productos").then().statusCode(200)
            .body("data[0].stock", equalTo(3))
            .body("data[0].miPendiente", equalTo(2))
            .body("data[0].miDeuda", equalTo(20.0f));
        como(gestor()).get("/api/tesoreria/movimientos?usuarioId=" + ruben).then().statusCode(200)
            .body("data", hasSize(1))
            .body("data[0].tipo", equalTo("CARGO"))
            .body("data[0].origen", equalTo("INVENTARIO"))
            .body("data[0].concepto", equalTo("Consumo · 2 × Botella de ron"));

        // Repone 1: le queda 1 por reponer (10 €)
        como(socio()).body(Map.of("cantidad", 1)).post(ruta(ron, "reponer")).then().statusCode(200)
            .body("data.cubiertas", equalTo(1))
            .body("data.stockResultante", equalTo(4));
        assertEquals(10.0f, saldo(ruben));
        como(gestor()).get("/api/tesoreria/movimientos?usuarioId=" + ruben).then()
            .body("data", hasSize(1))
            .body("data[0].concepto", equalTo("Consumo · 1 × Botella de ron (repuestas 1 de 2)"))
            .body("data[0].importe", equalTo(10.0f));

        // Repone 3 más: solo 1 cubre deuda; las otras 2 suman existencias sin dejar saldo a favor
        Integer reposicion = como(socio()).body(Map.of("cantidad", 3)).post(ruta(ron, "reponer")).then().statusCode(200)
            .body("data.cubiertas", equalTo(1))
            .body("data.stockResultante", equalTo(7))
            .extract().path("data.id");
        assertEquals(0.0f, saldo(ruben));
        como(socio()).get("/api/inventario/pendientes").then().body("data", hasSize(0));

        // Deshacer la última reposición vuelve a dejar 1 sin reponer
        como(socio()).post("/api/inventario/movimientos/" + reposicion + "/anular").then().statusCode(200);
        assertEquals(10.0f, saldo(ruben));
        como(socio()).get("/api/inventario/pendientes").then()
            .body("data", hasSize(1))
            .body("data[0].unidades", equalTo(1))
            .body("data[0].importe", equalTo(10.0f));
        como(gestor()).get("/api/inventario/productos").then().body("data[0].stock", equalTo(4));

        // Un consumo ya repuesto en parte no se deshace
        como(socio()).post("/api/inventario/movimientos/" + consumo + "/anular").then().statusCode(409);
    }

    @Test
    void reponerOtroProductoNoCompensaYElPrecioQuedaCongelado() {
        Integer ron = producto("Ron", 10, 5);
        Integer whisky = producto("Whisky", 15, 5);

        como(socio()).body(Map.of("cantidad", 1)).post(ruta(ron, "consumir")).then().statusCode(200);
        // El precio sube después: lo ya gastado sigue a 10 €
        como(gestor()).body(Map.of("nombre", "Ron", "precio", 12)).put("/api/inventario/productos/" + ron)
            .then().statusCode(200);
        como(socio()).body(Map.of("cantidad", 2)).post(ruta(whisky, "reponer")).then().statusCode(200)
            .body("data.cubiertas", equalTo(0));
        assertEquals(10.0f, saldo(ruben));

        como(socio()).body(Map.of("cantidad", 1)).post(ruta(ron, "consumir")).then().statusCode(200)
            .body("data.importePendiente", equalTo(12.0f));
        assertEquals(22.0f, saldo(ruben));
        // Al reponer 1, se cubre primero lo más antiguo
        como(socio()).body(Map.of("cantidad", 1)).post(ruta(ron, "reponer")).then().statusCode(200);
        assertEquals(12.0f, saldo(ruben));
    }

    @Test
    void sinPrecioSoloCuentanLasExistencias() {
        Integer papel = como(gestor()).body(Map.of("nombre", "Papel de cocina", "unidad", "rollo", "stockMinimo", 2,
                "stockInicial", 3))
            .post("/api/inventario/productos").then().statusCode(201)
            .body("data.precio", nullValue())
            .body("data.bajoMinimo", equalTo(false))
            .extract().path("data.id");
        como(socio()).body(Map.of("cantidad", 1)).post(ruta(papel, "consumir")).then().statusCode(200)
            .body("data.importePendiente", nullValue());
        assertEquals(0.0f, saldo(ruben));
        como(socio()).get("/api/inventario/productos").then()
            .body("data[0].stock", equalTo(2))
            .body("data[0].bajoMinimo", equalTo(true));
        como(socio()).get("/api/inventario/pendientes").then().body("data", hasSize(0));
    }

    @Test
    void comprasYRecuentosDeQuienGestiona() {
        Integer ron = producto("Ron", 10, 0);
        Map<String, Object> cuentas = como(gestor()).get("/api/tesoreria/cuentas").then().extract().path("data[0]");
        Integer caja = (Integer) cuentas.get("id");
        Integer bebida = como(gestor()).get("/api/tesoreria/categorias").then()
            .extract().path("data.find { it.codigo == 'COMIDA_BEBIDA' }.id");

        Integer compra = como(gestor()).body(Map.of("cantidad", 6, "importe", 48, "cuentaId", caja, "categoriaId", bebida))
            .post(ruta(ron, "compra")).then().statusCode(200)
            .body("data.stockResultante", equalTo(6))
            .extract().path("data.id");
        como(gestor()).get("/api/tesoreria/cuentas").then().body("data.find { it.id == " + caja + " }.saldo", equalTo(-48.0f));

        // Sin cuenta o categoría no se puede apuntar el gasto
        como(gestor()).body(Map.of("cantidad", 1, "importe", 8)).post(ruta(ron, "compra")).then().statusCode(400);

        // Deshacer la compra quita las existencias y anula el gasto
        como(gestor()).post("/api/inventario/movimientos/" + compra + "/anular").then().statusCode(200);
        como(gestor()).get("/api/tesoreria/cuentas").then().body("data.find { it.id == " + caja + " }.saldo", equalTo(0.0f));

        Integer recuento = como(gestor()).body(Map.of("stock", 4, "nota", "Contado el sábado"))
            .post(ruta(ron, "recuento")).then().statusCode(200)
            .body("data.variacion", equalTo(4))
            .body("data.stockResultante", equalTo(4))
            .body("data.deshacible", equalTo(false))
            .extract().path("data.id");
        como(gestor()).post("/api/inventario/movimientos/" + recuento + "/anular").then().statusCode(403);
        como(gestor()).get("/api/inventario/movimientos?productoId=" + ron).then().statusCode(200)
            .body("data", hasSize(2))
            .body("data[0].tipo", equalTo("RECUENTO"))
            .body("data[1].anulado", equalTo(true));

        // Con historial no se borra: se desactiva y deja de poder gastarse
        como(gestor()).delete("/api/inventario/productos/" + ron).then().statusCode(409);
        como(gestor()).body(Map.of("nombre", "Ron", "precio", 10, "activo", false)).put("/api/inventario/productos/" + ron)
            .then().statusCode(200);
        como(socio()).get("/api/inventario/productos").then().body("data", hasSize(0));
        como(socio()).body(Map.of("cantidad", 1)).post(ruta(ron, "consumir")).then().statusCode(409);
        como(gestor()).get("/api/inventario/productos?inactivos=true").then().body("data", hasSize(1));
    }

    @Test
    void cadaSocioSoloApuntaYDeshaceLoSuyo() {
        Integer ron = producto("Ron", 10, 5);
        // Un socio no puede apuntárselo a otro; quien gestiona, sí
        como(socio()).body(Map.of("cantidad", 1, "usuarioId", tere)).post(ruta(ron, "consumir")).then().statusCode(403);
        Integer deTere = como(gestor()).body(Map.of("cantidad", 1, "usuarioId", tere)).post(ruta(ron, "consumir"))
            .then().statusCode(200).body("data.usuarioId", equalTo(tere)).extract().path("data.id");
        assertEquals(10.0f, saldo(tere));

        // Ni deshace lo de otro ni ve su historial
        como(socio()).post("/api/inventario/movimientos/" + deTere + "/anular").then().statusCode(403);
        como(socio()).get("/api/inventario/movimientos?usuarioId=" + tere).then().statusCode(200).body("data", hasSize(0));
        como(socio()).get("/api/inventario/pendientes?todos=true").then().body("data", hasSize(0));
        como(gestor()).get("/api/inventario/pendientes?todos=true").then().body("data", hasSize(1))
            .body("data[0].usuarioId", equalTo(tere));

        // El catálogo es de quien gestiona
        como(socio()).body(Map.of("nombre", "Vino")).post("/api/inventario/productos").then().statusCode(403);
        como(gestor()).body(Map.of("nombre", "RON")).post("/api/inventario/productos").then().statusCode(409);
        como(gestor()).body(Map.of("nombre", "")).post("/api/inventario/productos").then().statusCode(400);
        como(gestor()).body(Map.of("cantidad", 0)).post(ruta(ron, "consumir")).then().statusCode(400);

        // Lo deshace quien gestiona: se anula el cargo y vuelven las existencias
        como(gestor()).post("/api/inventario/movimientos/" + deTere + "/anular").then().statusCode(200);
        assertEquals(0.0f, saldo(tere));
        como(gestor()).post("/api/inventario/movimientos/" + deTere + "/anular").then().statusCode(409);
        como(gestor()).get("/api/inventario/productos").then().body("data[0].stock", equalTo(5));
    }

    @Test
    void elRecordatorioDeLimpiezaDiceLoQueFaltaPorReponer() {
        Integer ron = producto("Botella de ron", 10, 5);
        como(socio()).body(Map.of("cantidad", 2)).post(ruta(ron, "consumir")).then().statusCode(200);
        mailbox.clear();
        QuarkusTransaction.requiringNew().run(() -> {
            em.createNativeQuery("INSERT INTO parametros (local_id, clave, valor, tipo) VALUES (:l, :c, '0', 'integer') "
                    + "ON CONFLICT (local_id, clave) DO UPDATE SET valor = EXCLUDED.valor")
                .setParameter("l", local).setParameter("c", RecordatoriosLimpieza.CLAVE).executeUpdate();
            em.createNativeQuery("INSERT INTO reservas_day (usuario_id, local_id, fecha_reserva, confirmada, cancelada, "
                    + "fecha_creacion) VALUES (:u, :l, :d, true, false, now())")
                .setParameter("u", ruben).setParameter("l", local).setParameter("d", LocalDate.now()).executeUpdate();
        });
        recordatorios.enviarPendientes(LocalDate.now());
        List<Mail> mails = mailbox.getMailsSentTo("ruben" + sufijo + "@example.com");
        assertEquals(1, mails.size());
        assertTrue(mails.get(0).getText().contains("2 × Botella de ron (20,00\u00a0€)"), mails.get(0).getText());
        assertTrue(mails.get(0).getHtml().contains("tienes sin reponer"));
    }

    // ========== AUXILIARES ==========

    private Integer producto(String nombre, int precio, int stock) {
        Map<String, Object> body = new HashMap<>(Map.of("nombre", nombre, "precio", precio, "stockInicial", stock,
            "unidad", "botella", "grupo", "Bebida"));
        return como(gestor()).body(body).post("/api/inventario/productos").then().statusCode(201)
            .body("data.stock", equalTo(stock))
            .extract().path("data.id");
    }

    private static String ruta(Integer producto, String accion) {
        return "/api/inventario/productos/" + producto + "/" + accion;
    }

    private float saldo(Integer usuario) {
        Number s = como(gestor()).get("/api/tesoreria/socios").then().statusCode(200)
            .extract().path("data.find { it.usuarioId == " + usuario + " }.saldo");
        return s == null ? 0f : s.floatValue();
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

    private String gestor() {
        return jwtService.generarJwt(tere, "tere@example.com", local, false, GESTOR, "t");
    }

    private String socio() {
        return jwtService.generarJwt(ruben, "ruben@example.com", local, false, SOCIO, "t");
    }

    private static RequestSpecification como(String token) {
        return given().header("Authorization", "Bearer " + token).contentType(ContentType.JSON);
    }
}
