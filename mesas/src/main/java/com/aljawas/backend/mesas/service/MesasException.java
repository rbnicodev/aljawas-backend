package com.aljawas.backend.mesas.service;

import com.aljawas.backend.shared.error.ApiException;
import jakarta.ws.rs.core.Response;

/** Error de negocio del módulo de mesas. Se convierte en respuesta de error con {@code ApiExceptionMapper}. */
public class MesasException extends ApiException {

    public MesasException(Response.Status status, String codigo, String mensaje) {
        super(status, codigo, mensaje);
    }
}
