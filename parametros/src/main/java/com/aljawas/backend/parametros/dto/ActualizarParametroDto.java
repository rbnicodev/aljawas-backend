package com.aljawas.backend.parametros.dto;

/** Edición parcial de parámetro. Los campos null no se modifican. */
public record ActualizarParametroDto(String valor, String tipo, String tooltip) {
}
