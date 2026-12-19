package com.aljawas.backend.news.dto;

import java.util.List;

/**
 * Alta o edición de una noticia. El autor es siempre el usuario del token y el local, el suyo (el god debe indicar
 * localId al crear). {@code publicar} solo se tiene en cuenta al crear: publica directamente en vez de dejar borrador.
 * {@code imagenes}: ids de adjuntos del tablón en orden (el primero es la portada); al editar, null las deja como están.
 */
public record CreateNoticiaDto(
        Integer localId,
        String titulo,
        String subtitulo,
        String contenido,
        String pie,
        String imagenUrl,
        Boolean fijada,
        Boolean publicar,
        List<Integer> imagenes) {

    public CreateNoticiaDto(Integer localId, String titulo, String subtitulo, String contenido, String pie,
                            String imagenUrl, Boolean fijada, Boolean publicar) {
        this(localId, titulo, subtitulo, contenido, pie, imagenUrl, fijada, publicar, null);
    }
}
