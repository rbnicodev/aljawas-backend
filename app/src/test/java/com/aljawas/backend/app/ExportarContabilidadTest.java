package com.aljawas.backend.app;

import com.aljawas.backend.auth.service.JwtService;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import java.io.ByteArrayInputStream;
import java.nio.charset.Charset;
import java.time.LocalDate;
import java.util.Map;
import java.util.Set;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openpdf.text.pdf.PdfReader;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Exportar la contabilidad de un periodo a Excel y PDF para la gestoría. */
@QuarkusTest
class ExportarContabilidadTest {

    private static final Set<String> TESORERO = Set.of("payments.listar", "payments.procesar");

    @Inject
    JwtService jwtService;

    @Inject
    EntityManager em;

    private Integer local;
    private Integer ana;
    private Integer tesorero;
    private Integer caja;
    private Integer banco;
    /** Año ya cerrado, para no chocar con fechas futuras. */
    private final int anio = LocalDate.now().getYear() - 1;

    @BeforeEach
    void preparar() {
        local = como(god()).body(Map.of("codigo", "EXP-" + System.nanoTime(), "nombre", "Peña Exportación"))
            .post("/api/locales").then().statusCode(201).extract().path("data.id");
        String sufijo = String.valueOf(System.nanoTime());
        QuarkusTransaction.requiringNew().run(() -> {
            ana = crearUsuario("Ana " + sufijo);
            tesorero = crearUsuario("Tere " + sufijo);
        });
        caja = como(tesorero()).get("/api/tesoreria/cuentas").then().statusCode(200).extract().path("data[0].id");
        banco = como(tesorero()).body(Map.of("nombre", "Banco", "tipo", "BANCO", "saldoInicial", 1000))
            .post("/api/tesoreria/cuentas").then().statusCode(201).extract().path("data.id");

        // Antes del periodo: cuenta para el saldo inicial, no para el resultado
        apuntar(Map.of("tipo", "INGRESO", "fecha", fecha(anio - 1, 12, 15), "concepto", "Donativo antiguo",
            "importe", 100, "cuentaId", caja, "categoriaId", categoria("DONACIONES")));
        // Dentro del periodo (primer semestre)
        apuntar(Map.of("tipo", "GASTO", "fecha", fecha(anio, 2, 10), "concepto", "Recibo de la luz", "importe", 80.5,
            "cuentaId", banco, "categoriaId", categoria("SUMINISTROS")));
        apuntar(Map.of("tipo", "CARGO", "fecha", fecha(anio, 3, 1), "concepto", "Cuota de marzo", "importe", 25,
            "usuarioId", ana));
        apuntar(Map.of("tipo", "COBRO", "fecha", fecha(anio, 3, 5), "concepto", "Paga Ana", "importe", 10,
            "cuentaId", caja, "usuarioId", ana));
        apuntar(Map.of("tipo", "TRASPASO", "fecha", fecha(anio, 4, 1), "concepto", "Al banco", "importe", 50,
            "cuentaId", caja, "cuentaDestinoId", banco));
        Integer anulado = apuntar(Map.of("tipo", "INGRESO", "fecha", fecha(anio, 5, 1), "concepto", "Error",
            "importe", 999, "cuentaId", caja, "categoriaId", categoria("DONACIONES")));
        como(tesorero()).body(Map.of("motivo", "Duplicado")).post("/api/tesoreria/movimientos/" + anulado + "/anular")
            .then().statusCode(200);
        // Después del periodo: no aparece
        apuntar(Map.of("tipo", "GASTO", "fecha", fecha(anio, 9, 1), "concepto", "Gasto de otoño", "importe", 40,
            "cuentaId", banco, "categoriaId", categoria("SUMINISTROS")));
    }

    @Test
    void excelConResumenLibroYSocios() throws Exception {
        byte[] xlsx = exportar("xlsx").then().statusCode(200)
            .contentType(containsString("spreadsheetml"))
            .header("Content-Disposition", containsString("contabilidad-" + anio + "-01-01-a-" + anio + "-06-30.xlsx"))
            .extract().asByteArray();

        try (XSSFWorkbook libro = new XSSFWorkbook(new ByteArrayInputStream(xlsx))) {
            assertEquals("Resumen", libro.getSheetName(0));
            assertEquals("Libro diario", libro.getSheetName(1));
            assertEquals("Socios", libro.getSheetName(2));

            Sheet resumen = libro.getSheet("Resumen");
            assertEquals("Peña Exportación", resumen.getRow(0).getCell(0).getStringCellValue());
            assertEquals(25.0, valorJunto(resumen, "Ingresos"));
            assertEquals(80.5, valorJunto(resumen, "Gastos"));
            assertEquals(-55.5, valorJunto(resumen, "Déficit"));
            // Caja: 100 del año anterior, +10 cobro, -50 traspaso → 60; banco: 1000 - 80,5 + 50 → 969,5
            Row filaCaja = filaQueEmpieza(resumen, "Caja");
            assertEquals(100.0, filaCaja.getCell(2).getNumericCellValue());
            assertEquals(10.0, filaCaja.getCell(3).getNumericCellValue());
            assertEquals(50.0, filaCaja.getCell(4).getNumericCellValue());
            assertEquals(60.0, filaCaja.getCell(5).getNumericCellValue());
            assertEquals(969.5, filaQueEmpieza(resumen, "Banco").getCell(5).getNumericCellValue());
            assertEquals(15.0, valorJunto(resumen, "Deben los socios"));

            Sheet diario = libro.getSheet("Libro diario");
            // Cabecera + 4 apuntes (ni el anulado ni los de fuera del periodo) + total
            assertEquals(5, diario.getLastRowNum());
            assertEquals("Recibo de la luz", diario.getRow(1).getCell(3).getStringCellValue());
            assertEquals("Caja → Banco", diario.getRow(4).getCell(5).getStringCellValue());
            Row total = diario.getRow(5);
            assertEquals(25.0, total.getCell(7).getNumericCellValue());
            assertEquals(80.5, total.getCell(8).getNumericCellValue());
            assertEquals(60.0, total.getCell(9).getNumericCellValue());

            Sheet socios = libro.getSheet("Socios");
            assertTrue(socios.getRow(3).getCell(1).getStringCellValue().startsWith("Ana "));
            assertEquals(15.0, socios.getRow(3).getCell(2).getNumericCellValue());
        }
    }

    @Test
    void pdfConLosMismosDatos() throws Exception {
        byte[] pdf = exportar("pdf").then().statusCode(200)
            .contentType("application/pdf")
            .extract().asByteArray();
        PdfReader lector = new PdfReader(pdf);
        // Helvetica sin incrustar: el texto va tal cual (en Windows-1252) en el contenido de cada página
        StringBuilder todo = new StringBuilder();
        for (int i = 1; i <= lector.getNumberOfPages(); i++) {
            todo.append(new String(lector.getPageContent(i), Charset.forName("windows-1252")));
        }
        lector.close();
        String portada = todo.toString();
        String diario = portada.substring(portada.indexOf("Libro diario"));
        assertTrue(portada.contains("Peña Exportación"), portada);
        assertTrue(portada.contains("DÉFICIT"), portada);
        assertTrue(portada.contains("55,50 €"), portada);
        assertTrue(portada.contains("969,50 €"), portada);
        assertTrue(diario.contains("Recibo de la luz"), diario);
        assertTrue(!diario.contains("Gasto de otoño") && !diario.contains("Error"), diario);
    }

    @Test
    void validacionesYPermisos() {
        exportar("doc").then().statusCode(400).body("error", equalTo("FORMATO_INVALIDO"));
        como(tesorero()).queryParam("formato", "pdf").queryParam("desde", fecha(anio, 6, 1))
            .queryParam("hasta", fecha(anio, 1, 1)).get("/api/tesoreria/exportar")
            .then().statusCode(400).body("error", equalTo("RANGO_INVALIDO"));
        String socio = jwtService.generarJwt(ana, "ana@example.com", local, false, Set.of("mesas.listar"), "t");
        como(socio).queryParam("formato", "xlsx").get("/api/tesoreria/exportar").then().statusCode(403);
        // Sin fechas: el año en curso
        como(tesorero()).queryParam("formato", "xlsx").get("/api/tesoreria/exportar").then().statusCode(200)
            .header("Content-Disposition", containsString("contabilidad-" + LocalDate.now().getYear() + "-01-01-a-"));
    }

    // ========== AUXILIARES ==========

    private io.restassured.response.Response exportar(String formato) {
        return como(tesorero()).queryParam("formato", formato).queryParam("desde", fecha(anio, 1, 1))
            .queryParam("hasta", fecha(anio, 6, 30)).get("/api/tesoreria/exportar");
    }

    private static double valorJunto(Sheet hoja, String rotulo) {
        return filaQueEmpieza(hoja, rotulo).getCell(1).getNumericCellValue();
    }

    private static Row filaQueEmpieza(Sheet hoja, String rotulo) {
        for (Row fila : hoja) {
            if (fila.getCell(0) != null && rotulo.equals(fila.getCell(0).toString())) {
                return fila;
            }
        }
        throw new AssertionError("No hay fila «" + rotulo + "»");
    }

    private static String fecha(int a, int m, int d) {
        return LocalDate.of(a, m, d).toString();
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

    private String tesorero() {
        return jwtService.generarJwt(tesorero, "u" + tesorero + "@example.com", local, false, TESORERO, "t");
    }

    private static RequestSpecification como(String token) {
        return given().header("Authorization", "Bearer " + token).contentType(ContentType.JSON);
    }
}
