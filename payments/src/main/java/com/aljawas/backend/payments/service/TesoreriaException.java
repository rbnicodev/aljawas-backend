package com.aljawas.backend.payments.service;

import com.aljawas.backend.shared.error.ApiException;
import jakarta.ws.rs.core.Response;

/** Error de negocio de la tesorería. */
public class TesoreriaException extends ApiException {

    public TesoreriaException(Response.Status status, String codigo, String mensaje) {
        super(status, codigo, mensaje);
    }

    public static TesoreriaException noEncontrado(String que) {
        return new TesoreriaException(Response.Status.NOT_FOUND, "NO_ENCONTRADO", que + " no encontrado");
    }

    public static TesoreriaException invalido(String mensaje) {
        return new TesoreriaException(Response.Status.BAD_REQUEST, "DATOS_INVALIDOS", mensaje);
    }
}
