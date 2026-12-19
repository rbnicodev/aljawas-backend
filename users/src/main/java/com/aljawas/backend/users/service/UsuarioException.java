package com.aljawas.backend.users.service;

import com.aljawas.backend.shared.error.ApiException;
import jakarta.ws.rs.core.Response;

/** Error de negocio del módulo de usuarios. Se convierte en respuesta de error con {@code ApiExceptionMapper}. */
public class UsuarioException extends ApiException {

    public UsuarioException(Response.Status status, String codigo, String mensaje) {
        super(status, codigo, mensaje);
    }
}
