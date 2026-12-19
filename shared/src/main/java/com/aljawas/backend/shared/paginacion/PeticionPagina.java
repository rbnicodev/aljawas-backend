package com.aljawas.backend.shared.paginacion;

import com.aljawas.backend.shared.error.ApiException;
import jakarta.ws.rs.core.Response;

/**
 * Página pedida por el cliente con los query params {@code page} (desde 1) y {@code pageSize}.
 * Sin parámetros: primera página de {@value #TAMANO_POR_DEFECTO} elementos.
 */
public record PeticionPagina(int page, int pageSize) {

    public static final int TAMANO_POR_DEFECTO = 20;
    public static final int TAMANO_MAXIMO = 100;

    public PeticionPagina {
        if (page < 1 || pageSize < 1 || pageSize > TAMANO_MAXIMO) {
            throw new ApiException(Response.Status.BAD_REQUEST, "PAGINACION_INVALIDA",
                "page debe ser ≥ 1 y pageSize entre 1 y " + TAMANO_MAXIMO);
        }
    }

    /** Construye la petición desde los query params (null = valor por defecto). */
    public static PeticionPagina de(Integer page, Integer pageSize) {
        return new PeticionPagina(page == null ? 1 : page, pageSize == null ? TAMANO_POR_DEFECTO : pageSize);
    }

    public int offset() {
        return (page - 1) * pageSize;
    }
}
