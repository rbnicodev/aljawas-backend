package com.aljawas.backend.payments.service;

import jakarta.ws.rs.core.Response;

/**
 * Error de negocio del módulo de pagos. Se traduce a una respuesta HTTP mediante {@code PaymentsExceptionMapper}.
 */
public class PaymentsException extends RuntimeException {

    private final Response.Status status;
    private final String codigo;

    public PaymentsException(Response.Status status, String codigo, String mensaje) {
        super(mensaje);
        this.status = status;
        this.codigo = codigo;
    }

    public Response.Status getStatus() {
        return status;
    }

    public String getCodigo() {
        return codigo;
    }
}
