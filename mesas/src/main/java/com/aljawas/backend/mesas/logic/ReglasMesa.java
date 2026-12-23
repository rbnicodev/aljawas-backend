package com.aljawas.backend.mesas.logic;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

/**
 * Reglas de negocio de las reservas de mesa. Sin dependencias de BBDD para poder testearlas en aislamiento.
 */
public final class ReglasMesa {

    private ReglasMesa() {}

    /**
     * Precio de una reserva: cada comensal adulto paga el menú de adulto y cada niño el menú infantil del turno.
     */
    public static BigDecimal precioReserva(int adultos, int ninos, BigDecimal precioMenuAdulto, BigDecimal precioMenuNino) {
        BigDecimal total = precioMenuAdulto.multiply(BigDecimal.valueOf(adultos))
            .add(precioMenuNino.multiply(BigDecimal.valueOf(ninos)));
        return total.setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * Comprueba si caben {@code nuevos} en el aforo. Aforo 0 significa sin límite.
     */
    public static boolean cabeEnAforo(int ocupados, int nuevos, int aforo) {
        return aforo == 0 || ocupados + nuevos <= aforo;
    }

    /**
     * Una acción sobre la reserva (editar o borrar) solo es posible hasta {@code horasLimite} antes del inicio del turno.
     */
    public static boolean dentroDePlazo(LocalDateTime ahora, LocalDateTime inicioTurno, int horasLimite) {
        return ahora.isBefore(inicioTurno.minusHours(horasLimite));
    }

    private static final int HORAS_ANTES_AVISO = 5;
    private static final int PRIMERA_HORA_AVISO = 10;
    private static final int ULTIMA_HORA_AVISO = 21;

    /** Los avisos a los socios salen entre las 10:00 y las 21:59. */
    public static boolean horaDeAvisar(LocalDateTime ahora) {
        return ahora.getHour() >= PRIMERA_HORA_AVISO && ahora.getHour() <= ULTIMA_HORA_AVISO;
    }

    /**
     * Cuándo avisar de que se acaba el plazo: 5 horas antes de {@code limite}. Si caería de noche o muy temprano, a las
     * 20:00 anteriores.
     */
    public static LocalDateTime momentoDeAvisar(LocalDateTime limite) {
        LocalDateTime momento = limite.minusHours(HORAS_ANTES_AVISO);
        if (horaDeAvisar(momento)) {
            return momento;
        }
        return momento.toLocalDate().minusDays(momento.getHour() < PRIMERA_HORA_AVISO ? 1 : 0).atTime(20, 0);
    }

    /**
     * Qué se puede hacer con una reserva según el momento. LIBRE: crear, aumentar y reducir/borrar.
     * SOLO_AUMENTAR: pasado el límite de borrado, solo se pueden añadir comensales. CERRADA: pasado el límite de edición.
     */
    public enum ModoEdicion { LIBRE, SOLO_AUMENTAR, CERRADA }

    public static ModoEdicion modoEdicion(LocalDateTime ahora, LocalDateTime inicioTurno,
                                          int horasLimiteBorrado, int horasLimiteEdicion) {
        // El cierre manda: un turno con límite de edición mayor que el de borrado se cierra antes de su límite de borrado
        if (!dentroDePlazo(ahora, inicioTurno, horasLimiteEdicion)) {
            return ModoEdicion.CERRADA;
        }
        if (dentroDePlazo(ahora, inicioTurno, horasLimiteBorrado)) {
            return ModoEdicion.LIBRE;
        }
        return ModoEdicion.SOLO_AUMENTAR;
    }
}
