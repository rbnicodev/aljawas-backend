package com.aljawas.backend.news.dto;

/**
 * Alta o edición de una noticia. El autor es siempre el usuario del token y el local, el suyo (el god debe indicar
 * localId al crear). {@code publicar} solo se tiene en cuenta al crear: publica directamente en vez de dejar borrador.
 */
public record CreateNoticiaDto(
        Integer localId,
        String titulo,
        String subtitulo,
        String contenido,
        String pie,
        String imagenUrl,
        Boolean fijada,
        Boolean publicar) {
}
