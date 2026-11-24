package com.aljawas.backend.mesas;

import com.aljawas.backend.mesas.service.MesasException;
import com.aljawas.backend.users.dto.ApiResponse;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

@Provider
public class MesasExceptionMapper implements ExceptionMapper<MesasException> {

    @Override
    public Response toResponse(MesasException e) {
        return Response.status(e.getStatus())
            .entity(ApiResponse.error(e.getCodigo(), e.getMessage()))
            .build();
    }
}
