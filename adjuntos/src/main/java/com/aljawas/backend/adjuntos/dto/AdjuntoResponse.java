package com.aljawas.backend.adjuntos.dto;

/** Archivo subido. El contenido se descarga en {@code GET /api/adjuntos/{id}} con el token. */
public record AdjuntoResponse(Integer id, String nombre, String tipoMime, Integer tamano) {
}
