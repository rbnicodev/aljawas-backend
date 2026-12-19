package com.aljawas.backend.shared.paginacion;

import com.aljawas.backend.shared.error.ApiException;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PaginaTest {

    private final List<Integer> cincuenta = IntStream.rangeClosed(1, 50).boxed().toList();

    @Test
    void valoresPorDefecto() {
        PeticionPagina p = PeticionPagina.de(null, null);
        assertEquals(1, p.page());
        assertEquals(PeticionPagina.TAMANO_POR_DEFECTO, p.pageSize());
    }

    @Test
    void paginaEnMemoria() {
        Pagina<Integer> segunda = Pagina.de(cincuenta, PeticionPagina.de(2, 20));
        assertEquals(List.of(21, 22, 23), segunda.items().subList(0, 3));
        assertEquals(50, segunda.total());
        assertTrue(segunda.hasMore());

        Pagina<Integer> tercera = Pagina.de(cincuenta, PeticionPagina.de(3, 20));
        assertEquals(10, tercera.items().size());
        assertFalse(tercera.hasMore());
    }

    @Test
    void paginaMasAllaDelFinalVieneVacia() {
        Pagina<Integer> p = Pagina.de(cincuenta, PeticionPagina.de(9, 20));
        assertTrue(p.items().isEmpty());
        assertEquals(50, p.total());
    }

    @Test
    void rechazaValoresInvalidos() {
        assertThrows(ApiException.class, () -> PeticionPagina.de(0, 20));
        assertThrows(ApiException.class, () -> PeticionPagina.de(1, 0));
        assertThrows(ApiException.class, () -> PeticionPagina.de(1, PeticionPagina.TAMANO_MAXIMO + 1));
    }

    @Test
    void mapConservaLosMetadatos() {
        Pagina<String> p = Pagina.de(cincuenta, PeticionPagina.de(1, 5)).map(String::valueOf);
        assertEquals(List.of("1", "2", "3", "4", "5"), p.items());
        assertEquals(50, p.total());
    }
}
