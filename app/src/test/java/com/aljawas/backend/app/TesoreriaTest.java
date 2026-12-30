package com.aljawas.backend.app;

import com.aljawas.backend.auth.service.JwtService;
import com.aljawas.backend.parametros.dto.ActualizarParametroDto;
import com.aljawas.backend.parametros.service.ParametrosService;
import com.aljawas.backend.payments.service.CuotasService;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.locks.LockSupport;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.hamcrest.Matchers.startsWith;

/**
 * Tesorería: saldos de cuentas y de socios, cuotas, cargos de menús, gastos adelantados y el resumen del año.
 */
@QuarkusTest
class TesoreriaTest {

    private static final Set<String> SOCIO = Set.of("mesas.listar", "mesas.reservar");
    private static final Set<String> TESORERO = Set.of("payments.listar", "payments.procesar");

    @Inject
    JwtService jwtService;

    @Inject
    EntityManager em;

    @Inject
    CuotasService cuotas;

    @Inject
    ParametrosService parametros;

    private Integer local;
    private Integer ana;
    private Integer luis;
    private Integer tesorero;
    private Integer caja;
    private final String hoy = LocalDate.now().toString();

    @BeforeEach
    void preparar() {
        local = como(god()).body(Map.of("codigo", "TES-" + System.nanoTime(), "nombre", "Local tesorería"))
            .post("/api/locales").then().statusCode(201).extract().path("data.id");
        String sufijo = String.valueOf(System.nanoTime());
        QuarkusTransaction.requiringNew().run(() -> {
            ana = crearUsuario("Ana " + sufijo);
            luis = crearUsuario("Luis " + sufijo);
            tesorero = crearUsuario("Tere " + sufijo);
        });
        // Todo local nace con su caja
        caja = como(tesorero()).get("/api/tesoreria/cuentas").then().statusCode(200)
            .body("data.nombre", contains("Caja")).extract().path("data[0].id");
    }

    @Test
    void cuentasYSaldosDeSocios() {
        Integer banco = como(tesorero()).body(Map.of("nombre", "Banco", "tipo", "BANCO", "saldoInicial", 1000))
            .post("/api/tesoreria/cuentas").then().statusCode(201).extract().path("data.id");
        int luz = categoria("SUMINISTROS");

        // Gasto pagado desde el banco y traspaso de la caja al banco
        apuntar(Map.of("tipo", "GASTO", "fecha", hoy, "concepto", "Recibo de la luz", "importe", 80.5,
            "cuentaId", banco, "categoriaId", luz));
        apuntar(Map.of("tipo", "INGRESO", "fecha", hoy, "concepto", "Donativo", "importe", 50,
            "cuentaId", caja, "categoriaId", categoria("DONACIONES")));
        apuntar(Map.of("tipo", "TRASPASO", "fecha", hoy, "concepto", "Ingreso en el banco", "importe", 30,
            "cuentaId", caja, "cuentaDestinoId", banco));

        // A Ana se le carga una aportación y paga parte en efectivo
        apuntar(Map.of("tipo", "CARGO", "fecha", hoy, "concepto", "Lotería de Navidad", "importe", 20, "usuarioId", ana));
        Integer cobro = apuntar(Map.of("tipo", "COBRO", "fecha", hoy, "concepto", "Pago lotería", "importe", 15,
            "cuentaId", caja, "usuarioId", ana));

        como(tesorero()).get("/api/tesoreria/cuentas").then().statusCode(200)
            .body("data.find { it.id == " + caja + " }.saldo", equalTo(35.0f))
            .body("data.find { it.id == " + banco + " }.saldo", equalTo(949.5f));
        como(tesorero()).get("/api/tesoreria/socios/" + ana).then().statusCode(200).body("data.saldo", equalTo(5.0f));
        como(socio(ana)).get("/api/tesoreria/mi-cuenta").then().statusCode(200).body("data.saldo", equalTo(5.0f));
        como(socio(ana)).get("/api/tesoreria/mi-cuenta/movimientos").then().statusCode(200)
            .body("data.efectoSocio", contains(-15.0f, 20.0f));

        // Anular el cobro: el dinero sale de la caja y Ana vuelve a deber 20
        como(tesorero()).body(Map.of("motivo", "Apuntado dos veces")).post("/api/tesoreria/movimientos/" + cobro + "/anular")
            .then().statusCode(200).body("data.anulado", equalTo(true));
        como(tesorero()).body(Map.of("motivo", "otra vez")).post("/api/tesoreria/movimientos/" + cobro + "/anular")
            .then().statusCode(409).body("error", equalTo("YA_ANULADO"));
        como(socio(ana)).get("/api/tesoreria/mi-cuenta").then().body("data.saldo", equalTo(20.0f));

        // Una cuenta con dinero no se cierra; el tipo de categoría debe cuadrar
        como(tesorero()).body(Map.of("nombre", "Banco", "tipo", "BANCO", "activa", false))
            .put("/api/tesoreria/cuentas/" + banco).then().statusCode(409).body("error", equalTo("CUENTA_CON_SALDO"));
        como(tesorero()).body(Map.of("tipo", "GASTO", "fecha", hoy, "concepto", "x", "importe", 1, "cuentaId", caja,
                "categoriaId", categoria("DONACIONES")))
            .post("/api/tesoreria/movimientos").then().statusCode(400);

        // Un socio no ve el libro ni el resumen
        como(socio(ana)).get("/api/tesoreria/movimientos").then().statusCode(403);
        como(socio(ana)).get("/api/tesoreria/resumen").then().statusCode(403);
        como(socio(luis)).get("/api/tesoreria/movimientos/" + cobro).then().statusCode(404);

        como(tesorero()).get("/api/tesoreria/resumen").then().statusCode(200)
            .body("data.ingresos", equalTo(70.0f))
            .body("data.gastos", equalTo(80.5f))
            .body("data.resultado", equalTo(-10.5f))
            .body("data.debenSocios", equalTo(20.0f))
            .body("data.totalCuentas", equalTo(969.5f));
    }

    @Test
    void cuotasMensualesYCargosPuntuales() {
        String mes = YearMonth.now().toString();
        assertEquals(0, cuotas.generar(local, YearMonth.now()), "sin cuota no se genera nada");

        // Una cuota nueva empieza por defecto el mes que viene: este mes no se carga
        como(tesorero()).body(Map.of("importe", 10)).put("/api/tesoreria/cuota").then().statusCode(200)
            .body("data.importe", equalTo(0)).body("data.proximoImporte", equalTo(10))
            .body("data.desde", equalTo(YearMonth.now().plusMonths(1).toString()));
        assertEquals(0, cuotas.generar(local, YearMonth.now()));
        como(tesorero()).body(Map.of("importe", 10, "desde", YearMonth.now().minusMonths(1).toString()))
            .put("/api/tesoreria/cuota").then().statusCode(400);

        // Desde este mes
        como(tesorero()).body(Map.of("importe", 10, "desde", mes)).put("/api/tesoreria/cuota").then().statusCode(200)
            .body("data.importe", equalTo(10)).body("data.desde", nullValue());
        como(tesorero()).body(Map.of("exento", true)).put("/api/tesoreria/socios/" + luis + "/exencion")
            .then().statusCode(200).body("data.exentoCuota", equalTo(true));

        // A Ana se le apunta a mano la cuota con la categoría Cuotas: cuenta como la de este mes
        Integer catCuotas = como(tesorero()).get("/api/tesoreria/categorias").then().statusCode(200)
            .extract().path("data.find { it.codigo == 'CUOTAS' }.id");
        como(tesorero()).body(Map.of("tipo", "CARGO", "fecha", hoy, "concepto", "Cuota a mano", "importe", 10,
                "categoriaId", catCuotas, "usuarioId", ana))
            .post("/api/tesoreria/movimientos").then().statusCode(201);
        como(tesorero()).body(Map.of("tipo", "CARGO", "fecha", hoy, "concepto", "Otra vez", "importe", 10,
                "categoriaId", catCuotas, "usuarioId", ana))
            .post("/api/tesoreria/movimientos").then().statusCode(409).body("error", equalTo("CUOTA_DUPLICADA"));

        assertEquals(1, cuotas.generar(local, YearMonth.now()), "solo el tesorero: Luis exento y Ana ya la tiene");
        assertEquals(0, cuotas.generar(local, YearMonth.now()));
        assertEquals(0, cuotas.generar(local, YearMonth.now().plusMonths(1)), "meses futuros no");
        como(tesorero()).get("/api/tesoreria/cuota").then().statusCode(200).body("data.cargadas", equalTo(2));

        // Cambiar el importe desde este mes ajusta las automáticas ya cargadas, no las apuntadas a mano
        como(tesorero()).body(Map.of("importe", 12, "desde", mes)).put("/api/tesoreria/cuota").then().statusCode(200);
        como(tesorero()).get("/api/tesoreria/movimientos?usuarioId=" + tesorero).then().statusCode(200)
            .body("data.find { it.concepto.startsWith('Cuota de ') }.importe", equalTo(12.0f));
        como(tesorero()).body(Map.of("importe", 10, "desde", mes)).put("/api/tesoreria/cuota").then().statusCode(200);

        // Anulada la cuota de Ana, no se vuelve a generar
        Integer cuotaAna = como(tesorero()).get("/api/tesoreria/movimientos?usuarioId=" + ana).then().statusCode(200)
            .body("data[0].concepto", equalTo("Cuota a mano")).extract().path("data[0].id");
        como(tesorero()).body(Map.of("motivo", "Socia nueva")).post("/api/tesoreria/movimientos/" + cuotaAna + "/anular")
            .then().statusCode(200);
        assertEquals(0, cuotas.generar(local, YearMonth.now()));

        // Cargo puntual a todos los socios
        como(tesorero()).body(Map.of("fecha", hoy, "concepto", "Derrama tejado", "importe", 25))
            .post("/api/tesoreria/cargos").then().statusCode(201).body("data.creados", equalTo(3));
        como(tesorero()).get("/api/tesoreria/socios").then().statusCode(200)
            .body("data.find { it.usuarioId == " + tesorero + " }.saldo", equalTo(35.0f))
            .body("data.find { it.usuarioId == " + ana + " }.saldo", equalTo(25.0f))
            .body("data.find { it.usuarioId == " + luis + " }.saldo", equalTo(25.0f));
    }

    @Test
    void gastoAdelantadoPorUnSocio() {
        Integer gasto = como(socio(ana)).body(Map.of("fecha", hoy, "concepto", "Bombillas", "importe", 12.4))
            .post("/api/tesoreria/mi-cuenta/gastos").then().statusCode(201)
            .body("data.estado", equalTo("PENDIENTE")).extract().path("data.id");
        // Pendiente no cuenta en su saldo
        como(socio(ana)).get("/api/tesoreria/mi-cuenta").then()
            .body("data.saldo", equalTo(0)).body("data.gastosPendientes", equalTo(1));
        como(tesorero()).get("/api/tesoreria/movimientos?estado=PENDIENTE").then().statusCode(200)
            .body("data.id", contains(gasto));
        // Otro socio no puede retirarlo
        como(socio(luis)).delete("/api/tesoreria/mi-cuenta/gastos/" + gasto).then().statusCode(404);

        como(tesorero()).body(Map.of("categoriaId", categoria("MATERIAL"), "cuentaId", caja))
            .post("/api/tesoreria/movimientos/" + gasto + "/aprobar").then().statusCode(200)
            .body("data.estado", equalTo("CONFIRMADO"));
        como(tesorero()).body(Map.of("categoriaId", categoria("MATERIAL")))
            .post("/api/tesoreria/movimientos/" + gasto + "/aprobar").then().statusCode(409).body("error", equalTo("NO_PENDIENTE"));
        // Aprobado y devuelto desde la caja: Ana queda a cero y la caja en negativo
        como(socio(ana)).get("/api/tesoreria/mi-cuenta").then().body("data.saldo", equalTo(0.0f));
        como(tesorero()).get("/api/tesoreria/cuentas").then().body("data[0].saldo", equalTo(-12.4f));

        // Otro gasto, rechazado
        Integer otro = como(socio(ana)).body(Map.of("fecha", hoy, "concepto", "Cervezas", "importe", 30))
            .post("/api/tesoreria/mi-cuenta/gastos").then().statusCode(201).extract().path("data.id");
        como(tesorero()).body(Map.of("motivo", "No es de la asociación"))
            .post("/api/tesoreria/movimientos/" + otro + "/rechazar").then().statusCode(200)
            .body("data.estado", equalTo("RECHAZADO"));
        como(socio(ana)).delete("/api/tesoreria/mi-cuenta/gastos/" + otro).then().statusCode(409);
    }

    @Test
    void lasReservasDeMesaCarganElMenuAlSocio() {
        como(gestorMesas()).body(Map.of("nombre", "Comida", "orden", 1, "diasDesdeInicio", 0, "horaInicio", "14:00:00"))
            .post("/api/mesas/plantillas?localId=" + local).then().statusCode(201);
        Integer programa = como(gestorMesas()).body(Map.of("nombre", "Fiestas", "fechaInicio", LocalDate.now().plusDays(20).toString()))
            .post("/api/mesas/programas?localId=" + local).then().statusCode(201).extract().path("data.id");
        Integer turno = como(gestorMesas()).get("/api/mesas/programas/" + programa + "/turnos").then().extract().path("data[0].id");
        como(gestorMesas()).body(Map.of("precioMenuAdulto", 18, "precioMenuNino", 9))
            .put("/api/mesas/turnos/" + turno + "/menu/precios").then().statusCode(200);
        Integer principal = como(gestorMesas()).body(Map.of("tipo", "principal", "nombre", "Paella"))
            .post("/api/mesas/turnos/" + turno + "/menu/platos").then().statusCode(201).extract().path("data.id");

        Integer reserva = como(socio(ana)).body(Map.of("ninos", 1, "comensales", List.of(Map.of("principalId", principal))))
            .post("/api/mesas/turnos/" + turno + "/reservas").then().statusCode(201).extract().path("data.id");
        como(socio(ana)).get("/api/tesoreria/mi-cuenta/movimientos").then().statusCode(200)
            .body("data.concepto", contains("Menú · Comida (1 adulto, 1 niño)"))
            .body("data[0].importe", equalTo(27.0f));

        como(socio(ana)).body(Map.of("ninos", 0, "comensales", List.of(Map.of("principalId", principal),
                Map.of("principalId", principal))))
            .put("/api/mesas/reservas/" + reserva).then().statusCode(200);
        como(socio(ana)).get("/api/tesoreria/mi-cuenta").then().body("data.saldo", equalTo(36.0f));
        como(socio(ana)).get("/api/tesoreria/mi-cuenta/movimientos").then()
            .body("data.concepto", contains("Menú · Comida (2 adultos)"));

        como(socio(ana)).delete("/api/mesas/reservas/" + reserva).then().statusCode(200);
        como(socio(ana)).get("/api/tesoreria/mi-cuenta").then().body("data.saldo", equalTo(0));
        como(tesorero()).get("/api/tesoreria/movimientos?anulados=true&usuarioId=" + ana).then()
            .body("data.motivoAnulacion", hasItem("Reserva cancelada"))
            .body("data.anulado", not(hasItem(false)));
    }

    /** La fila se retiene hasta que las dos peticiones esperan: la segunda debe ver lo que hizo la primera. */
    @Test
    void aprobarUnGastoDosVecesALaVezSoloLoDevuelveUnaVez() throws Exception {
        Integer gasto = como(socio(ana)).body(Map.of("fecha", hoy, "concepto", "Bombillas", "importe", 12.4))
            .post("/api/tesoreria/mi-cuenta/gastos").then().statusCode(201).extract().path("data.id");
        Map<String, Object> cuerpo = Map.of("categoriaId", categoria("MATERIAL"), "cuentaId", caja);
        List<CompletableFuture<Integer>> respuestas = new ArrayList<>();
        QuarkusTransaction.requiringNew().run(() -> {
            em.createNativeQuery("SELECT id FROM movimientos WHERE id = :id FOR UPDATE").setParameter("id", gasto).getSingleResult();
            for (int i = 0; i < 2; i++) {
                respuestas.add(CompletableFuture.supplyAsync(() -> como(tesorero()).body(cuerpo)
                    .post("/api/tesoreria/movimientos/" + gasto + "/aprobar").statusCode(), r -> new Thread(r).start()));
            }
            LockSupport.parkNanos(Duration.ofMillis(1500).toNanos());
        });
        assertEquals(List.of(200, 409), List.of(respuestas.get(0).get(), respuestas.get(1).get()).stream().sorted().toList());
        como(socio(ana)).get("/api/tesoreria/mi-cuenta").then().body("data.saldo", equalTo(0.0f));
        como(tesorero()).get("/api/tesoreria/cuentas").then().body("data[0].saldo", equalTo(-12.4f));
    }

    @Test
    void ponerLaCuotaACeroPorErrorSePuedeRectificar() {
        fijarCuotaDeEsteMes(10);
        assertEquals(3, cuotas.generar(local, YearMonth.now()));
        // La de Luis la anula el tesorero a propósito: esa no vuelve
        Integer deLuis = como(tesorero()).get("/api/tesoreria/movimientos?usuarioId=" + luis).then().extract().path("data[0].id");
        como(tesorero()).body(Map.of("motivo", "Perdonada")).post("/api/tesoreria/movimientos/" + deLuis + "/anular").then().statusCode(200);

        fijarCuotaDeEsteMes(0);
        assertEquals(0, cuotas.generar(local, YearMonth.now()));
        fijarCuotaDeEsteMes(10);
        assertEquals(2, cuotas.generar(local, YearMonth.now()));
        assertEquals(0, cuotas.generar(local, YearMonth.now()));
        como(socio(ana)).get("/api/tesoreria/mi-cuenta").then().body("data.saldo", equalTo(10.0f));
        como(socio(luis)).get("/api/tesoreria/mi-cuenta").then().body("data.saldo", equalTo(0));
    }

    @Test
    void laCuotaDelMesSiguienteSeCargaElDia28() {
        YearMonth mes = YearMonth.now();
        YearMonth siguiente = mes.plusMonths(1);
        fijarCuotaDeEsteMes(10);
        assertEquals(3, cuotas.generarPendientes(local, mes.atDay(27)), "aún no toca: solo este mes");
        assertEquals(3, cuotas.generarPendientes(local, mes.atDay(28)));
        assertEquals(0, cuotas.generarPendientes(local, mes.atEndOfMonth()));
        assertEquals(0, cuotas.generarPendientes(local, siguiente.atDay(1)));
        como(socio(ana)).get("/api/tesoreria/mi-cuenta/movimientos").then()
            .body("data.fecha", contains(siguiente.atDay(1).toString(), mes.atDay(1).toString()));

        como(tesorero()).get("/api/tesoreria/cuota").then().body("data.cargadas", equalTo(3)).body("data.adelantadas", equalTo(3));

        // Un cambio para el mes que viene corrige las que ya se cargaron, y solo esas
        como(tesorero()).body(Map.of("importe", 12)).put("/api/tesoreria/cuota").then().statusCode(200);
        como(socio(ana)).get("/api/tesoreria/mi-cuenta").then().body("data.saldo", equalTo(22.0f));
        como(tesorero()).body(Map.of("importe", 0)).put("/api/tesoreria/cuota").then().statusCode(200);
        como(socio(ana)).get("/api/tesoreria/mi-cuenta").then().body("data.saldo", equalTo(10.0f));
        como(tesorero()).body(Map.of("importe", 10)).put("/api/tesoreria/cuota").then().statusCode(200);
        assertEquals(3, cuotas.generarPendientes(local, mes.atEndOfMonth()));
    }

    @Test
    void enMesesCortosSeCargaElUltimoDia() {
        fijarCuotaDeEsteMes(10);
        parametros.actualizar(local, CuotasService.PARAMETRO_DIA, new ActualizarParametroDto("31", null, null));
        assertEquals(3, cuotas.generarPendientes(local, LocalDate.of(2091, 2, 27)));
        assertEquals(3, cuotas.generarPendientes(local, LocalDate.of(2091, 2, 28)));
        como(tesorero()).get("/api/tesoreria/movimientos?usuarioId=" + ana + "&desde=2091-03-01").then()
            .body("data.concepto", contains("Cuota de marzo 2091"));
    }

    @Test
    void conCeroLaCuotaNoSeAdelanta() {
        fijarCuotaDeEsteMes(10);
        como(tesorero()).get("/api/tesoreria/cuota").then().body("data.diaCarga", equalTo(28));
        como(tesorero()).body(Map.of("dia", 32)).put("/api/tesoreria/cuota/dia-carga").then().statusCode(400);
        como(socio(ana)).body(Map.of("dia", 1)).put("/api/tesoreria/cuota/dia-carga").then().statusCode(403);
        como(tesorero()).body(Map.of("dia", 0)).put("/api/tesoreria/cuota/dia-carga").then().statusCode(200)
            .body("data.diaCarga", equalTo(0)).body("data.adelantadas", equalTo(0));
        assertEquals(3, cuotas.generarPendientes(local, YearMonth.now().atEndOfMonth()), "solo la de este mes");
        assertEquals(3, cuotas.generarPendientes(local, YearMonth.now().plusMonths(1).atDay(1)));
    }

    @Test
    void cambiarElPrecioOLaFechaPoneAlDiaLasReservasYaHechas() {
        como(gestorMesas()).body(Map.of("nombre", "Comida", "orden", 1, "diasDesdeInicio", 0, "horaInicio", "14:00:00"))
            .post("/api/mesas/plantillas").then().statusCode(201);
        LocalDate dia = LocalDate.now().plusDays(20);
        Integer programa = como(gestorMesas()).body(Map.of("nombre", "Fiestas", "fechaInicio", dia.toString()))
            .post("/api/mesas/programas").then().statusCode(201).extract().path("data.id");
        Integer turno = como(gestorMesas()).get("/api/mesas/programas/" + programa + "/turnos").then().extract().path("data[0].id");
        Integer plato = como(gestorMesas()).body(Map.of("tipo", "principal", "nombre", "Paella"))
            .post("/api/mesas/turnos/" + turno + "/menu/platos").then().statusCode(201).extract().path("data.id");
        // Reservan antes de que haya precio
        for (Integer socio : List.of(ana, luis)) {
            como(socio(socio)).body(Map.of("ninos", 1, "comensales", List.of(Map.of("principalId", plato))))
                .post("/api/mesas/turnos/" + turno + "/reservas").then().statusCode(201);
        }
        precios(turno, 18, 9);
        como(socio(ana)).get("/api/tesoreria/mi-cuenta").then().body("data.saldo", equalTo(27.0f));
        como(socio(ana)).get("/api/mesas/reservas/mias").then().body("data[0].precioTotal", equalTo(27.0f));

        // El tesorero perdona a Luis: no se le vuelve a cargar aunque cambie el turno o el precio
        Integer deLuis = como(tesorero()).get("/api/tesoreria/movimientos?usuarioId=" + luis).then().extract().path("data[0].id");
        como(tesorero()).body(Map.of("motivo", "Invitado")).post("/api/tesoreria/movimientos/" + deLuis + "/anular").then().statusCode(200);

        como(gestorMesas()).body(Map.of("nombre", "Comida grande", "fecha", dia.plusDays(1).toString(), "horaInicio", "14:00:00"))
            .put("/api/mesas/turnos/" + turno).then().statusCode(200);
        como(socio(ana)).get("/api/tesoreria/mi-cuenta/movimientos").then()
            .body("data.concepto", contains("Menú · Comida grande (1 adulto, 1 niño)"))
            .body("data.fecha", contains(dia.plusDays(1).toString()));
        como(gestorMesas()).body(Map.of("nombre", "Fiestas", "fechaInicio", dia.plusDays(5).toString()))
            .put("/api/mesas/programas/" + programa).then().statusCode(200);
        como(socio(ana)).get("/api/tesoreria/mi-cuenta/movimientos").then()
            .body("data.fecha", contains(dia.plusDays(6).toString()));

        precios(turno, 20, 10);
        como(socio(ana)).get("/api/tesoreria/mi-cuenta").then().body("data.saldo", equalTo(30.0f));
        como(socio(luis)).get("/api/tesoreria/mi-cuenta").then().body("data.saldo", equalTo(0));
        precios(turno, 0, 0);
        como(socio(ana)).get("/api/tesoreria/mi-cuenta").then().body("data.saldo", equalTo(0));
    }

    private void precios(Integer turno, int adulto, int nino) {
        como(gestorMesas()).body(Map.of("precioMenuAdulto", adulto, "precioMenuNino", nino))
            .put("/api/mesas/turnos/" + turno + "/menu/precios").then().statusCode(200);
    }

    private void fijarCuotaDeEsteMes(int importe) {
        como(tesorero()).body(Map.of("importe", importe, "desde", YearMonth.now().toString()))
            .put("/api/tesoreria/cuota").then().statusCode(200);
    }

    private Integer apuntar(Map<String, Object> cuerpo) {
        return como(tesorero()).body(cuerpo).post("/api/tesoreria/movimientos").then().statusCode(201)
            .extract().path("data.id");
    }

    private int categoria(String codigo) {
        return como(tesorero()).get("/api/tesoreria/categorias").then().statusCode(200)
            .extract().path("data.find { it.codigo == '" + codigo + "' }.id");
    }

    private Integer crearUsuario(String nombre) {
        return ((Number) em.createNativeQuery("INSERT INTO usuarios (nombre, email, local_id, es_god, activo, fecha_creacion) "
                + "VALUES (:n, :e, :l, false, true, now()) RETURNING id")
            .setParameter("n", nombre)
            .setParameter("e", nombre.replace(' ', '.').toLowerCase() + "@example.com")
            .setParameter("l", local)
            .getSingleResult()).intValue();
    }

    private String god() {
        return jwtService.generarJwt(1, "god@aljawas.local", null, true, Set.of(), "t");
    }

    private String gestorMesas() {
        return jwtService.generarJwt(luis, "gestor@example.com", local, false, Set.of("mesas.listar", "mesas.gestionar", "menus.listar",
            "menus.crear", "menus.editar", "menus.eliminar"), "t");
    }

    private String socio(Integer usuario) {
        return jwtService.generarJwt(usuario, "u" + usuario + "@example.com", local, false, SOCIO, "t");
    }

    private String tesorero() {
        return jwtService.generarJwt(tesorero, "u" + tesorero + "@example.com", local, false, TESORERO, "t");
    }

    private static RequestSpecification como(String token) {
        return given().header("Authorization", "Bearer " + token).contentType(ContentType.JSON);
    }
}
