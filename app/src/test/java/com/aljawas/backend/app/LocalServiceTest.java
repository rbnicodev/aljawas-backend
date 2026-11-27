package com.aljawas.backend.app;

import com.aljawas.backend.locales.dto.CreateLocalDto;
import com.aljawas.backend.locales.model.Local;
import com.aljawas.backend.locales.service.LocalService;
import com.aljawas.backend.parametros.service.ParametrosService;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

@QuarkusTest
class LocalServiceTest {

    @Inject
    LocalService locales;

    @Inject
    ParametrosService parametros;

    @Test
    void crearLocalInicializaSusParametrosConElCatalogo() {
        Local local = locales.crear(nuevoDto("LOC-" + UUID.randomUUID()));

        assertEquals(Optional.of(40), parametros.entero(local.getId(), "mesas.aforo_adultos_por_turno"));
    }

    @Test
    void rechazaCodigoDeLocalDuplicado() {
        String codigo = "LOC-" + UUID.randomUUID();
        locales.crear(nuevoDto(codigo));

        assertThrows(IllegalStateException.class, () -> locales.crear(nuevoDto(codigo)));
    }

    @Test
    void desactivarNoBorraElLocal() {
        Local local = locales.crear(nuevoDto("LOC-" + UUID.randomUUID()));

        assertEquals(true, locales.desactivar(local.getId()));

        assertFalse(locales.obtenerPorId(local.getId()).orElseThrow().getActivo());
    }

    private CreateLocalDto nuevoDto(String codigo) {
        CreateLocalDto dto = new CreateLocalDto();
        dto.setCodigo(codigo);
        dto.setNombre("Local de prueba " + codigo);
        return dto;
    }
}
