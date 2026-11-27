package com.aljawas.backend.users.service;

import jakarta.ws.rs.core.Response;

public class UsuarioException extends RuntimeException {

    private final Response.Status status;
    private final String codigo;

    public UsuarioException(Response.Status status, String codigo, String mensaje) {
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
