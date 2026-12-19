package com.aljawas.backend.adjuntos.service;

import io.quarkus.scheduler.Scheduled;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.time.Duration;
import java.util.List;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

/**
 * Cada noche borra los adjuntos huérfanos (subidos y nunca usados, o quitados de su noticia o movimiento). Se dejan
 * unos días de margen para no tocar fotos de algo que alguien está escribiendo.
 */
@ApplicationScoped
public class LimpiezaAdjuntos {

    private static final Logger LOG = Logger.getLogger(LimpiezaAdjuntos.class);

    @Inject
    AdjuntosService adjuntos;

    @ConfigProperty(name = "aljawas.adjuntos.margen-huerfanos", defaultValue = "P2D")
    Duration margen;

    @Scheduled(cron = "{aljawas.adjuntos.cron-limpieza:0 45 3 * * ?}", identity = "limpieza-adjuntos")
    void limpiar() {
        try {
            List<String> rutas = adjuntos.quitarHuerfanos(margen);
            if (!rutas.isEmpty()) {
                LOG.infof("Adjuntos huérfanos eliminados: %d (archivos borrados: %d)", rutas.size(),
                    adjuntos.borrarArchivos(rutas));
            }
        } catch (RuntimeException e) {
            LOG.error("No se pudo limpiar los adjuntos huérfanos", e);
        }
    }
}
