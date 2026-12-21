package com.aljawas.backend.app.demo;

import io.quarkus.scheduler.Scheduled;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

/** Cada 5 minutos borra los locales de demo con más de {@code aljawas.demo.minutos}. */
@ApplicationScoped
public class LimpiezaDemo {

    private static final Logger LOG = Logger.getLogger(LimpiezaDemo.class);

    @ConfigProperty(name = "aljawas.demo.minutos", defaultValue = "60")
    int minutos;

    @Inject
    DemoService demo;

    /** Desactivable solo para los tests, que comparten BBDD con el resto. */
    @ConfigProperty(name = "aljawas.demo.cerrar-cuentas-ajenas", defaultValue = "true")
    boolean cerrarCuentasAjenas;

    void alArrancar(@jakarta.enterprise.event.Observes io.quarkus.runtime.StartupEvent e) {
        if (demo.activa() && cerrarCuentasAjenas) {
            LOG.infof("Demo: %d cuentas ajenas a la demo desactivadas", demo.cerrarCuentasAjenas());
        }
    }

    @Scheduled(every = "5m", delayed = "1m", identity = "limpieza-demo")
    void programada() {
        if (demo.activa()) {
            limpiar();
        }
    }

    /** Devuelve cuántos locales se han borrado. */
    public int limpiar() {
        int borrados = 0;
        for (int localId : demo.caducados(minutos)) {
            try {
                demo.borrarArchivos(demo.borrar(localId));
                borrados++;
            } catch (RuntimeException e) {
                LOG.errorf(e, "No se pudo borrar el local de demo %d", localId);
            }
        }
        if (borrados > 0) {
            LOG.infof("Demo: %d locales caducados borrados", borrados);
        }
        return borrados;
    }
}
