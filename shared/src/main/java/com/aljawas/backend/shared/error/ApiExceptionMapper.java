package com.aljawas.backend.shared.error;

import com.aljawas.backend.shared.ApiResponse;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

@Provider
public class ApiExceptionMapper implements ExceptionMapper<ApiException> {

    @Override
    public Response toResponse(ApiException e) {
        Response.ResponseBuilder respuesta = Response.status(e.getStatus())
            .type(MediaType.APPLICATION_JSON)
            .entity(ApiResponse.error(e.getCodigo(), e.getMessage()));
        e.getCabeceras().forEach(respuesta::header);
        return respuesta.build();
    }
}
