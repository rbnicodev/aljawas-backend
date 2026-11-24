package com.aljawas.backend.mesas.service;

import jakarta.ws.rs.core.Response;

/**
 * Error de negocio del módulo de mesas. Se traduce a una respuesta HTTP mediante {@code MesasExceptionMapper}.
 */
public class MesasException extends RuntimeException {

    private final Response.Status status;
    private final String codigo;

    public MesasException(Response.Status status, String codigo, String mensaje) {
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
