package com.aljawas.backend.shared.error;

import jakarta.ws.rs.core.Response;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Error de negocio con código HTTP y código estable para el frontend (p. ej. {@code FUERA_DE_PLAZO}).
 * {@link ApiExceptionMapper} lo convierte en {@code ApiResponse.error(codigo, mensaje)}.
 * Las excepciones de cada módulo extienden de esta.
 */
public class ApiException extends RuntimeException {

    private final Response.Status status;
    private final String codigo;
    private final Map<String, Object> cabeceras = new LinkedHashMap<>();

    public ApiException(Response.Status status, String codigo, String mensaje) {
        super(mensaje);
        this.status = status;
        this.codigo = codigo;
    }

    /** Añade una cabecera HTTP a la respuesta de error (p. ej. {@code Retry-After}). */
    public ApiException conCabecera(String nombre, Object valor) {
        cabeceras.put(nombre, valor);
        return this;
    }

    public Response.Status getStatus() {
        return status;
    }

    public String getCodigo() {
        return codigo;
    }

    public Map<String, Object> getCabeceras() {
        return Collections.unmodifiableMap(cabeceras);
    }
}
