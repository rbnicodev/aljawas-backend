package com.aljawas.backend.shared.paginacion;

import java.util.List;
import java.util.function.Function;

/** Una página de resultados y el total de elementos que cumplen el filtro. */
public record Pagina<T>(List<T> items, long total, int page, int pageSize) {

    public boolean hasMore() {
        return (long) page * pageSize < total;
    }

    public <R> Pagina<R> map(Function<T, R> conversion) {
        return new Pagina<>(items.stream().map(conversion).toList(), total, page, pageSize);
    }

    /** Pagina en memoria una lista ya filtrada y ordenada (para listados pequeños). */
    public static <T> Pagina<T> de(List<T> todos, PeticionPagina peticion) {
        int desde = Math.min(peticion.offset(), todos.size());
        int hasta = Math.min(desde + peticion.pageSize(), todos.size());
        return new Pagina<>(List.copyOf(todos.subList(desde, hasta)), todos.size(), peticion.page(), peticion.pageSize());
    }
}
