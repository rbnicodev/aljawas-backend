package com.aljawas.backend.mesas.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * Turno que aún no ha empezado, con lo que necesita la app para listarlo de un vistazo.
 *
 * @param modo         qué puede hacer el usuario con su reserva ahora: LIBRE (crear, cambiar, borrar),
 *                     SOLO_AUMENTAR (solo añadir comensales) o CERRADA. Para gestores siempre LIBRE
 * @param limiteBorrado hasta cuándo se pueden quitar comensales o borrar la reserva
 * @param limiteEdicion hasta cuándo se puede reservar o añadir comensales
 * @param miReservaId  la reserva del usuario en este turno, o null
 * @param platos       número de platos disponibles en el menú (0 = menú sin preparar)
 */
public record TurnoProximoResponse(
    Integer id,
    Integer programaId,
    String programaNombre,
    String nombre,
    LocalDate fecha,
    LocalTime horaInicio,
    BigDecimal precioAdulto,
    BigDecimal precioNino,
    long platos,
    long adultosOcupados,
    int adultosAforo,
    long ninosOcupados,
    int ninosAforo,
    Integer miReservaId,
    String modo,
    LocalDateTime limiteBorrado,
    LocalDateTime limiteEdicion
) {}
