package com.aljawas.backend.payments;

import com.aljawas.backend.payments.service.PaymentsException;
import com.aljawas.backend.users.dto.ApiResponse;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

@Provider
public class PaymentsExceptionMapper implements ExceptionMapper<PaymentsException> {

    @Override
    public Response toResponse(PaymentsException e) {
        return Response.status(e.getStatus())
            .entity(ApiResponse.error(e.getCodigo(), e.getMessage()))
            .build();
    }
}
