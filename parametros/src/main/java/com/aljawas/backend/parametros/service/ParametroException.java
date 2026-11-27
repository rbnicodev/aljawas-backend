package com.aljawas.backend.parametros.service;

import jakarta.ws.rs.core.Response;

/** Error de negocio con el estado HTTP con el que debe responder el resource. */
public class ParametroException extends RuntimeException {

    private final Response.Status status;
    private final String codigo;

    public ParametroException(Response.Status status, String codigo, String mensaje) {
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
