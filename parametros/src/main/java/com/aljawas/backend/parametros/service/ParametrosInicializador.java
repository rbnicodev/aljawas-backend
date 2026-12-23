package com.aljawas.backend.parametros.service;

import com.aljawas.backend.parametros.model.ParametrosPorDefecto;
import com.aljawas.backend.parametros.model.ValorPorDefecto;
import io.quarkus.runtime.StartupEvent;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Properties;

@ApplicationScoped
public class ParametrosInicializador {

    static final String FICHERO_TOOLTIPS = "/parametros.properties";

    @Inject
    ParametrosService parametros;

    @Inject
    ParametrosComunesService comunes;

    void alArrancar(@Observes StartupEvent evento) {
        parametros.inicializarTodosLosLocales(valoresValidados(), cargarTooltips());
    }

    /**
     * Debe llamarse desde el proceso de alta de un local, dentro de su misma transacción.
     */
    public void inicializarLocal(Integer localId) {
        parametros.inicializarLocal(localId, valoresValidados(), cargarTooltips());
    }

    private Map<String, ValorPorDefecto> valoresValidados() {
        if (!ParametrosPorDefecto.VALORES.keySet().equals(cargarTooltips().stringPropertyNames())) {
            throw new IllegalStateException("Las claves de " + FICHERO_TOOLTIPS
                + " no coinciden con ParametrosPorDefecto.VALORES");
        }
        return comunes.valores();
    }

    static Properties cargarTooltips() {
        Properties tooltips = new Properties();
        try (InputStream in = ParametrosInicializador.class.getResourceAsStream(FICHERO_TOOLTIPS)) {
            if (in == null) {
                throw new IllegalStateException("No se encuentra " + FICHERO_TOOLTIPS);
            }
            tooltips.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo leer " + FICHERO_TOOLTIPS, e);
        }
        return tooltips;
    }
}
