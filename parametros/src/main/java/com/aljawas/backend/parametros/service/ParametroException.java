package com.aljawas.backend.parametros.service;

import com.aljawas.backend.shared.error.ApiException;
import jakarta.ws.rs.core.Response;

/** Error de negocio del módulo de parámetros. Se convierte en respuesta de error con {@code ApiExceptionMapper}. */
public class ParametroException extends ApiException {

    public ParametroException(Response.Status status, String codigo, String mensaje) {
        super(status, codigo, mensaje);
    }
}
