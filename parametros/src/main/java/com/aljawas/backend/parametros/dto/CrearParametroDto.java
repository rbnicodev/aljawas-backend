package com.aljawas.backend.parametros.dto;

/** Alta de parámetro. Si tipo es null se usa string. */
public record CrearParametroDto(String clave, String valor, String tipo, String tooltip) {
}
