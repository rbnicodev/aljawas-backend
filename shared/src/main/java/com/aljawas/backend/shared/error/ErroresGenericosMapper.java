package com.aljawas.backend.shared.error;

import com.aljawas.backend.shared.ApiResponse;
import com.fasterxml.jackson.core.JsonProcessingException;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.jboss.logging.Logger;
import org.jboss.resteasy.reactive.server.ServerExceptionMapper;

/**
 * Formato de error único para lo que no es {@link ApiException}: errores de JAX-RS (404 de ruta,
 * 405, 415...), JSON mal formado y cualquier excepción no prevista (500, sin filtrar detalles internos).
 */
public class ErroresGenericosMapper {

    private static final Logger log = Logger.getLogger(ErroresGenericosMapper.class);

    @ServerExceptionMapper
    public Response jsonInvalido(JsonProcessingException e) {
        return error(400, CodigosError.JSON_INVALIDO, "El cuerpo de la petición no es un JSON válido");
    }

    @ServerExceptionMapper
    public Response webApplication(WebApplicationException e) {
        Response original = e.getResponse();
        int status = original.getStatus();
        if (e.getCause() instanceof JsonProcessingException) {
            return jsonInvalido((JsonProcessingException) e.getCause());
        }
        if (status >= 500) {
            log.error("Error del servidor", e);
        }
        return error(status, CodigosError.deEstado(status), CodigosError.mensajeDeEstado(status));
    }

    @ServerExceptionMapper
    public Response inesperado(Exception e) {
        log.error("Error no controlado", e);
        return error(500, CodigosError.ERROR_INTERNO, CodigosError.mensajeDeEstado(500));
    }

    static Response error(int status, String codigo, String mensaje) {
        return Response.status(status)
            .type(MediaType.APPLICATION_JSON)
            .entity(ApiResponse.error(codigo, mensaje))
            .build();
    }
}
