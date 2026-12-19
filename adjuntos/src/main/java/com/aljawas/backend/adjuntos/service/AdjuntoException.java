package com.aljawas.backend.adjuntos.service;

import com.aljawas.backend.shared.error.ApiException;
import jakarta.ws.rs.core.Response;

public class AdjuntoException extends ApiException {

    public AdjuntoException(Response.Status status, String codigo, String mensaje) {
        super(status, codigo, mensaje);
    }

    public static AdjuntoException noEncontrado() {
        return new AdjuntoException(Response.Status.NOT_FOUND, "NO_ENCONTRADO", "Archivo no encontrado");
    }
}
