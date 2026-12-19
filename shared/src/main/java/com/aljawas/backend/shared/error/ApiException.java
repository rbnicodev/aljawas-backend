package com.aljawas.backend.shared.error;

import jakarta.ws.rs.core.Response;

/**
 * Error de negocio con código HTTP y código estable para el frontend (p. ej. {@code FUERA_DE_PLAZO}).
 * {@link ApiExceptionMapper} lo convierte en {@code ApiResponse.error(codigo, mensaje)}.
 * Las excepciones de cada módulo extienden de esta.
 */
public class ApiException extends RuntimeException {

    private final Response.Status status;
    private final String codigo;

    public ApiException(Response.Status status, String codigo, String mensaje) {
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
