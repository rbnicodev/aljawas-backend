package com.aljawas.backend.payments.service;

import com.aljawas.backend.shared.error.ApiException;
import jakarta.ws.rs.core.Response;

/** Error de negocio del módulo de pagos. Se convierte en respuesta de error con {@code ApiExceptionMapper}. */
public class PaymentsException extends ApiException {

    public PaymentsException(Response.Status status, String codigo, String mensaje) {
        super(status, codigo, mensaje);
    }
}
