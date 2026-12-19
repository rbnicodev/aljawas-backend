package com.aljawas.backend.shared.error;

import jakarta.ws.rs.core.Response;

/** Códigos de error genéricos, comunes a todos los módulos. */
public final class CodigosError {

    public static final String PETICION_INVALIDA = "PETICION_INVALIDA";
    public static final String JSON_INVALIDO = "JSON_INVALIDO";
    public static final String NO_AUTENTICADO = "NO_AUTENTICADO";
    public static final String SIN_PERMISOS = "SIN_PERMISOS";
    public static final String NO_ENCONTRADO = "NO_ENCONTRADO";
    public static final String METODO_NO_PERMITIDO = "METODO_NO_PERMITIDO";
    public static final String CONFLICTO = "CONFLICTO";
    public static final String TIPO_NO_SOPORTADO = "TIPO_NO_SOPORTADO";
    public static final String DEMASIADAS_PETICIONES = "DEMASIADAS_PETICIONES";
    public static final String ERROR_INTERNO = "ERROR_INTERNO";

    private CodigosError() {
    }

    /** Código genérico para un estado HTTP de error. */
    public static String deEstado(int status) {
        return switch (status) {
            case 400 -> PETICION_INVALIDA;
            case 401 -> NO_AUTENTICADO;
            case 403 -> SIN_PERMISOS;
            case 404 -> NO_ENCONTRADO;
            case 405 -> METODO_NO_PERMITIDO;
            case 409 -> CONFLICTO;
            case 415 -> TIPO_NO_SOPORTADO;
            case 429 -> DEMASIADAS_PETICIONES;
            default -> status >= 500 ? ERROR_INTERNO : PETICION_INVALIDA;
        };
    }

    /** Mensaje genérico para un estado HTTP de error. */
    public static String mensajeDeEstado(int status) {
        return switch (status) {
            case 400 -> "Petición no válida";
            case 401 -> "No autenticado. Por favor inicia sesión";
            case 403 -> "No tienes permisos para acceder a este recurso";
            case 404 -> "Recurso no encontrado";
            case 405 -> "Método no permitido";
            case 415 -> "Tipo de contenido no soportado";
            default -> status >= 500
                ? "Error del servidor. Por favor intenta más tarde"
                : Response.Status.fromStatusCode(status) != null
                    ? Response.Status.fromStatusCode(status).getReasonPhrase()
                    : "Error";
        };
    }
}
