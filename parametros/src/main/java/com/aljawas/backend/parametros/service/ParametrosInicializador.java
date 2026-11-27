package com.aljawas.backend.parametros.service;

import com.aljawas.backend.parametros.model.ParametrosPorDefecto;
import io.quarkus.runtime.StartupEvent;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Properties;

@ApplicationScoped
public class ParametrosInicializador {

    static final String FICHERO_TOOLTIPS = "/parametros.properties";

    @Inject
    ParametrosService parametros;

    void alArrancar(@Observes StartupEvent evento) {
        Properties tooltips = cargarTooltips();
        var claves = ParametrosPorDefecto.VALORES.keySet();
        if (!claves.equals(tooltips.stringPropertyNames())) {
            throw new IllegalStateException("Las claves de " + FICHERO_TOOLTIPS
                + " no coinciden con ParametrosPorDefecto.VALORES");
        }
        parametros.inicializar(ParametrosPorDefecto.VALORES, tooltips);
    }

    static Properties cargarTooltips() {
        Properties tooltips = new Properties();
        try (InputStream in = ParametrosInicializador.class.getResourceAsStream(FICHERO_TOOLTIPS)) {
            if (in == null) {
                throw new IllegalStateException("No se encuentra " + FICHERO_TOOLTIPS);
            }
            tooltips.load(in);
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo leer " + FICHERO_TOOLTIPS, e);
        }
        return tooltips;
    }
}
