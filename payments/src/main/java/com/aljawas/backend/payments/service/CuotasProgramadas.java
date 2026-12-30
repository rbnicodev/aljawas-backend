package com.aljawas.backend.payments.service;

import io.quarkus.scheduler.Scheduled;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.time.LocalDate;
import org.jboss.logging.Logger;

/**
 * Genera cada día las cuotas del mes en curso que falten y, los últimos días, las del siguiente. Es idempotente: si el servidor estuvo parado el día 1,
 * se ponen al día en la siguiente ejecución, y los socios dados de alta a mitad de mes también reciben la suya.
 */
@ApplicationScoped
public class CuotasProgramadas {

    private static final Logger LOG = Logger.getLogger(CuotasProgramadas.class);

    @Inject
    CuotasService cuotas;

    @Scheduled(cron = "{aljawas.tesoreria.cron-cuotas:0 15 3 * * ?}", identity = "cuotas-mensuales")
    void generar() {
        LocalDate hoy = LocalDate.now();
        for (Integer local : cuotas.localesConCuota()) {
            try {
                int creadas = cuotas.generarPendientes(local, hoy);
                if (creadas > 0) {
                    LOG.infof("Cuotas generadas en el local %d: %d", local, creadas);
                }
            } catch (RuntimeException e) {
                LOG.errorf(e, "No se pudieron generar las cuotas del local %d", local);
            }
        }
    }
}
