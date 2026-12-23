package com.aljawas.backend.app;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.path.json.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * El documento /openapi.json es el contrato del que el frontend genera su cliente.
 * Estas comprobaciones evitan que un endpoint nuevo rompa la generación o quede sin tipar.
 */
@QuarkusTest
class ContratoOpenApiTest {

    private static final Set<String> METODOS_HTTP = Set.of("get", "post", "put", "delete", "patch");
    private JsonPath spec;

    @BeforeEach
    void cargar() {
        spec = given().when().get("/openapi.json").then().statusCode(200).extract().jsonPath();
    }

    @Test
    void operacionesConIdUnicoYEtiqueta() {
        Set<String> ids = new HashSet<>();
        operaciones().forEach((ruta, operacion) -> {
            String id = (String) operacion.get("operationId");
            assertNotNull(id, "Sin operationId: " + ruta);
            assertTrue(ids.add(id), "operationId repetido: " + id);
            assertEquals(1, ((List<?>) operacion.get("tags")).size(), "Una etiqueta por operación: " + ruta);
        });
    }

    @Test
    void noDesapareceNadaDeLoQueUsaElFrontend() throws java.io.IOException {
        Set<String> actuales = new HashSet<>();
        operaciones().forEach((ruta, operacion) -> actuales.add(ruta + " " + operacion.get("operationId")));
        try (var fichero = getClass().getResourceAsStream("/contrato-frontend.txt")) {
            List<String> faltan = new String(fichero.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).lines()
                .filter(l -> !l.isBlank() && !l.startsWith("#") && !actuales.contains(l)).toList();
            assertTrue(faltan.isEmpty(), "El frontend publicado dejaría de funcionar sin: " + faltan);
        }
    }

    @Test
    void respuestasDeExitoUsanElEnvoltorioTipado() {
        List<String> sinTipar = new ArrayList<>();
        operaciones().forEach((ruta, operacion) -> respuestas(operacion).forEach((codigo, respuesta) -> {
            if (!codigo.startsWith("2") || codigo.equals("204") || esBinaria(respuesta)) {
                return;
            }
            String ref = refJson(respuesta);
            if (ref == null || !ref.startsWith("#/components/schemas/ApiResponse")) {
                sinTipar.add(ruta + " " + codigo);
            }
        }));
        assertTrue(sinTipar.isEmpty(), "Respuestas sin ApiResponse<T>: " + sinTipar);
    }

    @Test
    void erroresUsanElEsquemaComun() {
        operaciones().forEach((ruta, operacion) -> respuestas(operacion).forEach((codigo, respuesta) -> {
            if (codigo.startsWith("4") || codigo.equals("default")) {
                assertEquals("#/components/schemas/RespuestaError", refJson(respuesta), ruta + " " + codigo);
            }
        }));
    }

    @Test
    void endpointsProtegidosDeclaranSeguridad() {
        Map<String, Map<String, Object>> ops = operaciones();
        assertNotNull(spec.get("components.securitySchemes.jwt"));
        assertTrue(ops.get("GET /api/users").containsKey("security"));
        assertTrue(ops.get("GET /api/mesas/plantillas").containsKey("security"), "@Secure a nivel de clase");
        assertTrue(!ops.get("POST /api/auth/login").containsKey("security"), "login es público");
        assertTrue(((String) ops.get("GET /api/users").get("description")).contains("users.listar"));
        assertTrue(((String) ops.get("GET /api/mesas/plantillas").get("description")).contains("mesas.listar"));
    }

    @Test
    void codigosDeEstadoReales() {
        Map<String, Map<String, Object>> ops = operaciones();
        assertTrue(respuestas(ops.get("POST /api/users")).containsKey("201"));
        assertTrue(respuestas(ops.get("POST /api/auth/logout")).containsKey("204"));
        assertTrue(!respuestas(ops.get("POST /api/auth/logout")).containsKey("201"));
    }

    @SuppressWarnings("unchecked")
    private Map<String, Map<String, Object>> operaciones() {
        Map<String, Map<String, Object>> resultado = new java.util.TreeMap<>();
        Map<String, Map<String, Object>> rutas = spec.getMap("paths");
        rutas.forEach((ruta, item) -> item.forEach((metodo, operacion) -> {
            if (METODOS_HTTP.contains(metodo)) {
                resultado.put(metodo.toUpperCase() + " " + ruta, (Map<String, Object>) operacion);
            }
        }));
        return resultado;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Map<String, Object>> respuestas(Map<String, Object> operacion) {
        return (Map<String, Map<String, Object>>) operacion.get("responses");
    }

    /** Descargas de archivos: la respuesta no es JSON. */
    @SuppressWarnings("unchecked")
    private static boolean esBinaria(Map<String, Object> respuesta) {
        Map<String, Object> contenido = (Map<String, Object>) respuesta.get("content");
        return contenido != null && !contenido.isEmpty() && !contenido.containsKey("application/json");
    }

    @SuppressWarnings("unchecked")
    private static String refJson(Map<String, Object> respuesta) {
        Map<String, Object> contenido = (Map<String, Object>) respuesta.get("content");
        if (contenido == null || !contenido.containsKey("application/json")) {
            return null;
        }
        Map<String, Object> esquema = (Map<String, Object>) ((Map<String, Object>) contenido.get("application/json")).get("schema");
        return esquema == null ? null : (String) esquema.get("$ref");
    }
}
