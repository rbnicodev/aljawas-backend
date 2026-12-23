package com.aljawas.backend.payments.service;

import com.aljawas.backend.notificaciones.Notificacion;
import com.aljawas.backend.notificaciones.TipoNotificacion;
import com.aljawas.backend.notificaciones.service.NotificacionesService;
import com.aljawas.backend.payments.dto.MovimientoResponse;
import com.aljawas.backend.shared.ajustes.Ajuste;
import com.aljawas.backend.shared.ajustes.Ajustes;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.scheduler.Scheduled;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Notificaciones push de tesorería: a quien la lleva, lo que hay que revisar o pagar; al socio, lo suyo. */
@ApplicationScoped
public class NotificacionesPago {

    private static final Locale ES = Locale.of("es", "ES");

    @Inject
    EntityManager em;

    @Inject
    Ajustes ajustes;

    @Inject
    NotificacionesService notificaciones;

    /** Un socio ha comunicado un gasto que adelantó. */
    public void gastoPorRevisar(Integer localId, Integer socioId, MovimientoResponse gasto) {
        notificaciones.aLocal(localId, TipoNotificacion.PAGOS_POR_REVISAR, socioId, new Notificacion("Gasto por revisar",
            gasto.usuarioNombre() + ": " + gasto.concepto() + ", " + euros(gasto.importe()),
            "/pagos/movimientos/" + gasto.id(), "gasto-" + gasto.id()));
    }

    /** Al socio: tesorería ha aprobado o rechazado el gasto que comunicó. */
    public void gastoRevisado(MovimientoResponse gasto, Integer revisorId, boolean reembolsado) {
        if (gasto.usuarioId().equals(revisorId)) {
            return;
        }
        boolean rechazado = "RECHAZADO".equals(gasto.estado());
        String detalle = gasto.concepto() + ", " + euros(gasto.importe()) + ". ";
        notificaciones.aUsuario(gasto.usuarioId(), TipoNotificacion.PAGOS, new Notificacion(
            rechazado ? "Gasto rechazado" : "Gasto aprobado",
            detalle + (rechazado ? "Motivo: " + gasto.motivoRechazo()
                : reembolsado ? "Ya consta como reembolsado." : "Queda apuntado a tu favor."),
            "/pagos/movimientos/" + gasto.id(), "gasto-" + gasto.id()));
    }

    /** Al socio: lo que debe, junto al email mensual. */
    void deuda(Integer socioId, BigDecimal importe) {
        notificaciones.aUsuario(socioId, TipoNotificacion.PAGOS, new Notificacion("Tienes " + euros(importe) + " pendientes",
            "Puedes ver el detalle en Pagos. Si ya lo has pagado, avisa a tesorería.", "/pagos", "deuda"));
    }

    /** Los gastos fijos se generan de madrugada: se avisa a la hora de los avisos ({@link Ajuste#AVISOS_HORA}). */
    @Scheduled(cron = "{aljawas.tesoreria.cron-notificar-pagos:0 10 * * * ?}", identity = "notificar-pagos")
    void programado() {
        if (ajustes.activo(Ajuste.AVISOS_ACTIVOS) && LocalTime.now().getHour() == ajustes.entero(Ajuste.AVISOS_HORA)) {
            pagosDeHoy(LocalDate.now());
        }
    }

    /** Avisa en cada local de los pagos pendientes cuyo día es hoy. */
    @SuppressWarnings("unchecked")
    public void pagosDeHoy(LocalDate hoy) {
        List<Object[]> filas = QuarkusTransaction.requiringNew().call(() -> em.createNativeQuery("SELECT p.local_id, COUNT(*), SUM(p.importe), MIN(p.concepto) "
                + "FROM pagos_pendientes p JOIN locales l ON l.id = p.local_id AND l.activo "
                + "WHERE p.estado = 'PENDIENTE' AND p.fecha = :hoy GROUP BY p.local_id")
            .setParameter("hoy", java.sql.Date.valueOf(hoy)).getResultList());
        for (Object[] f : filas) {
            int cuantos = ((Number) f[1]).intValue();
            String total = euros((BigDecimal) f[2]);
            notificaciones.aLocal(((Number) f[0]).intValue(), TipoNotificacion.PAGOS_POR_REVISAR, Set.of(), new Notificacion(
                cuantos == 1 ? "Pago pendiente" : cuantos + " pagos pendientes",
                cuantos == 1 ? f[3] + ", " + total : "En total, " + total, "/pagos/tesoreria", "pagos-" + hoy));
        }
    }

    private static String euros(BigDecimal importe) {
        return NumberFormat.getCurrencyInstance(ES).format(importe);
    }
}
