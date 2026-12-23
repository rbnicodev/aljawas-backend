package com.aljawas.backend.app.openapi;

import com.aljawas.backend.auth.annotation.Secure;
import io.quarkus.smallrye.openapi.OpenApiFilter;
import org.eclipse.microprofile.openapi.OASFactory;
import org.eclipse.microprofile.openapi.OASFilter;
import org.eclipse.microprofile.openapi.models.Components;
import org.eclipse.microprofile.openapi.models.OpenAPI;
import org.eclipse.microprofile.openapi.models.Operation;
import org.eclipse.microprofile.openapi.models.PathItem;
import org.eclipse.microprofile.openapi.models.media.Content;
import org.eclipse.microprofile.openapi.models.media.MediaType;
import org.eclipse.microprofile.openapi.models.media.Schema;
import org.eclipse.microprofile.openapi.models.responses.APIResponse;
import org.eclipse.microprofile.openapi.models.responses.APIResponses;
import org.eclipse.microprofile.openapi.models.security.SecurityScheme;
import org.jboss.resteasy.reactive.ResponseStatus;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Completa el documento OpenAPI generado para que sea un contrato utilizable por el frontend
 * (generación de cliente desde {@code /openapi.json}).
 * <ul>
 *   <li>Lee {@link Secure} de cada endpoint: añade el esquema Bearer, las respuestas 401/403 y los permisos requeridos.</li>
 *   <li>Aplica {@link ResponseStatus} (p. ej. 201), que SmallRye no refleja por sí solo.</li>
 *   <li>Añade el esquema común de error {@code RespuestaError} a todas las respuestas de error.</li>
 *   <li>Agrupa por etiqueta de módulo y deja operationIds cortos y únicos (nombre del método Java).</li>
 * </ul>
 * Requiere {@code quarkus.smallrye-openapi.operation-id-strategy=package-class-method}: el operationId
 * original identifica la clase y el método, y aquí se sustituye por el definitivo.
 */
@OpenApiFilter(OpenApiFilter.RunStage.BUILD)
public class ContratoApiFilter implements OASFilter {

    static final String ESQUEMA_ERROR = "RespuestaError";
    static final String ESQUEMA_SEGURIDAD = "jwt";

    /** Etiqueta (módulo) de cada recurso; los no listados usan el nombre de la clase sin "Resource". */
    private static final Map<String, String> ETIQUETAS = Map.ofEntries(
        Map.entry("AuthResource", "Auth"),
        Map.entry("DevAuthResource", "Auth"),
        Map.entry("UsersResource", "Usuarios"),
        Map.entry("PerfilesResource", "Perfiles"),
        Map.entry("LocalResource", "Locales"),
        Map.entry("NewsResource", "Noticias"),
        Map.entry("AdjuntosResource", "Adjuntos"),
        Map.entry("TesoreriaResource", "Tesoreria"),
        Map.entry("MesasResource", "Mesas"),
        Map.entry("ReservaDayResource", "Reservas"),
        Map.entry("ParametrosResource", "Parametros"));

    private static final Map<String, String> DESCRIPCION_ERROR = Map.of(
        "400", "Petición inválida",
        "401", "No autenticado: falta el token o no es válido (NO_AUTENTICADO)",
        "403", "Sin permisos para la operación (SIN_PERMISOS)",
        "404", "No encontrado (NO_ENCONTRADO)",
        "409", "Conflicto con el estado actual (CONFLICTO)",
        "429", "Demasiadas peticiones (DEMASIADAS_PETICIONES); ver cabecera Retry-After");

    private static final String DESCRIPCION = """
        Backend de Aljawas (gestión de locales de ocio).

        **Formato de respuesta.** Todo endpoint JSON responde con un envoltorio:
        éxito `{ "success": true, "data": ..., "message": "..." }`;
        error `{ "success": false, "error": "CODIGO", "message": "..." }` (esquema `RespuestaError`).
        El frontend debe decidir por `error` (código estable en mayúsculas) y mostrar `message`.

        **Paginación.** Los listados paginados aceptan `?page=` (desde 1, por defecto 1) y `?pageSize=`
        (por defecto 20, máximo 100) y añaden `pagination: { total, page, pageSize, hasMore }`.

        **Autenticación.** `Authorization: Bearer <access token>`. El access token caduca pronto:
        renovarlo con `POST /api/auth/refresh`, que rota también el refresh token (guardar siempre el nuevo).

        **Aislamiento por local.** Un usuario solo ve datos de su local; pedir recursos de otro local
        responde 404. El usuario god administra la plataforma (`/api/plataforma`,
        `/api/locales`) y la configuración de cada local indicando `localId`, pero no accede a los datos de los
        socios: en el resto de endpoints recibe 403.

        Catálogo de códigos de error y convenciones: `docs/API.md` del repositorio.
        """;

    @Override
    public void filterOpenAPI(OpenAPI openAPI) {
        if (openAPI.getInfo() != null) {
            openAPI.getInfo().setDescription(DESCRIPCION);
        }
        Components componentes = openAPI.getComponents();
        if (componentes == null) {
            componentes = OASFactory.createComponents();
            openAPI.setComponents(componentes);
        }
        componentes.addSchema(ESQUEMA_ERROR, esquemaError());
        componentes.addSecurityScheme(ESQUEMA_SEGURIDAD, OASFactory.createSecurityScheme()
            .type(SecurityScheme.Type.HTTP)
            .scheme("bearer")
            .bearerFormat("JWT")
            .description("Access token devuelto por /api/auth/login, los callbacks OAuth o /api/auth/refresh"));
        if (componentes.getSchemas() != null) {
            componentes.getSchemas().forEach((nombre, esquema) -> {
                if (nombre.startsWith("ApiResponse")) {
                    ajustarEnvoltorio(esquema);
                }
            });
        }

        Map<String, Integer> usosNombre = new HashMap<>();
        Map<Operation, Method> metodos = new HashMap<>();
        if (openAPI.getPaths() == null || openAPI.getPaths().getPathItems() == null) {
            return;
        }
        for (PathItem item : openAPI.getPaths().getPathItems().values()) {
            for (Operation operacion : item.getOperations().values()) {
                Method metodo = metodoJava(operacion.getOperationId());
                if (metodo != null) {
                    metodos.put(operacion, metodo);
                    usosNombre.merge(metodo.getName(), 1, Integer::sum);
                }
            }
        }
        metodos.forEach((operacion, metodo) -> completar(operacion, metodo, usosNombre.get(metodo.getName()) > 1));
    }

    private void completar(Operation operacion, Method metodo, boolean nombreRepetido) {
        String clase = metodo.getDeclaringClass().getSimpleName();
        String etiqueta = ETIQUETAS.getOrDefault(clase, clase.replace("Resource", ""));
        operacion.setTags(List.of(etiqueta));
        operacion.setOperationId(nombreRepetido ? etiqueta.toLowerCase() + capitalizar(metodo.getName()) : metodo.getName());

        if (operacion.getResponses() == null) {
            operacion.setResponses(OASFactory.createAPIResponses());
        }
        APIResponses respuestas = operacion.getResponses();

        // SmallRye documenta un POST void como 201; JAX-RS responde 204 No Content
        if (metodo.getReturnType() == void.class && respuestas.hasAPIResponse("201")) {
            respuestas.removeAPIResponse("201");
            respuestas.addAPIResponse("204", OASFactory.createAPIResponse().description("No Content"));
        }

        ResponseStatus estado = metodo.getAnnotation(ResponseStatus.class);
        if (estado != null && respuestas.hasAPIResponse("200")) {
            APIResponse ok = respuestas.getAPIResponse("200");
            respuestas.removeAPIResponse("200");
            ok.setDescription(estado.value() == 201 ? "Created" : ok.getDescription());
            respuestas.addAPIResponse(String.valueOf(estado.value()), ok);
        }

        Secure secure = metodo.getAnnotation(Secure.class);
        if (secure == null) {
            secure = metodo.getDeclaringClass().getAnnotation(Secure.class);
        }
        if (secure != null) {
            operacion.addSecurityRequirement(OASFactory.createSecurityRequirement().addScheme(ESQUEMA_SEGURIDAD));
            respuestas.addAPIResponse("401", respuestaError("401"));
            if (secure.godOnly() || secure.permissions().length > 0) {
                respuestas.addAPIResponse("403", respuestaError("403"));
            }
            operacion.setDescription(unir(operacion.getDescription(), descripcionSeguridad(secure)));
        }

        // Las respuestas de error que SmallRye infiere (p. ej. 400) llegan sin cuerpo: se les pone el esquema común
        new TreeMap<>(respuestas.getAPIResponses()).forEach((codigo, respuesta) -> {
            if (codigo.startsWith("4") || codigo.startsWith("5")) {
                respuestas.addAPIResponse(codigo, respuestaError(codigo));
            }
        });
        respuestas.setDefaultValue(OASFactory.createAPIResponse()
            .description("Error. El campo error trae el código estable (ver docs/API.md)")
            .content(contenidoError()));
    }

    private static String descripcionSeguridad(Secure secure) {
        if (secure.godOnly()) {
            return "**Seguridad:** solo usuario god.";
        }
        if (secure.permissions().length == 0) {
            return "**Seguridad:** requiere estar autenticado.";
        }
        return "**Seguridad:** requiere alguno de estos permisos: "
            + String.join(", ", Arrays.stream(secure.permissions()).map(p -> "`" + p + "`").toList())
            + (secure.god() ? " (el usuario god también pasa)." : ".");
    }

    /** Las respuestas de éxito nunca traen {@code error}; success y message siempre vienen. */
    private static void ajustarEnvoltorio(Schema esquema) {
        if (esquema.getProperties() != null) {
            esquema.removeProperty("error");
            esquema.setRequired(List.of("success", "message"));
            Schema paginacion = esquema.getProperties().get("pagination");
            if (paginacion != null) {
                esquema.addProperty("pagination", OASFactory.createSchema()
                    .ref(paginacion.getRef())
                    .description("Solo en listados paginados (?page=&pageSize=)"));
            }
        }
    }

    private static Schema esquemaError() {
        return OASFactory.createSchema()
            .addType(Schema.SchemaType.OBJECT)
            .description("Respuesta de error común a toda la API")
            .addProperty("success", OASFactory.createSchema().addType(Schema.SchemaType.BOOLEAN)
                .enumeration(List.of(false)))
            .addProperty("error", OASFactory.createSchema().addType(Schema.SchemaType.STRING)
                .description("Código estable en mayúsculas para el frontend (p. ej. NO_ENCONTRADO, FUERA_DE_PLAZO)")
                .example("NO_ENCONTRADO"))
            .addProperty("message", OASFactory.createSchema().addType(Schema.SchemaType.STRING)
                .description("Texto en español para mostrar al usuario"))
            .addProperty("data", OASFactory.createSchema().addType(Schema.SchemaType.NULL))
            .required(List.of("success", "error", "message"));
    }

    private static APIResponse respuestaError(String codigo) {
        return OASFactory.createAPIResponse()
            .description(DESCRIPCION_ERROR.getOrDefault(codigo, "Error"))
            .content(contenidoError());
    }

    private static Content contenidoError() {
        MediaType json = OASFactory.createMediaType()
            .schema(OASFactory.createSchema().ref("#/components/schemas/" + ESQUEMA_ERROR));
        return OASFactory.createContent().addMediaType("application/json", json);
    }

    /** operationId con la estrategia package-class-method: {@code com.x.Clase_metodo}. */
    private static Method metodoJava(String operationId) {
        if (operationId == null) {
            return null;
        }
        int separador = operationId.lastIndexOf('_');
        if (separador < 0) {
            return null;
        }
        String nombreClase = operationId.substring(0, separador);
        String nombreMetodo = operationId.substring(separador + 1);
        try {
            Class<?> clase = Class.forName(nombreClase, false, Thread.currentThread().getContextClassLoader());
            return Arrays.stream(clase.getDeclaredMethods())
                .filter(m -> m.getName().equals(nombreMetodo))
                .findFirst()
                .orElse(null);
        } catch (ClassNotFoundException e) {
            return null;
        }
    }

    private static String capitalizar(String texto) {
        return Character.toUpperCase(texto.charAt(0)) + texto.substring(1);
    }

    private static String unir(String actual, String extra) {
        return actual == null || actual.isBlank() ? extra : actual + "\n\n" + extra;
    }
}
