package com.aljawas.backend.locales.dto;

import java.time.LocalDateTime;

/**
 * Mensaje para todos tal como lo ve quien lo publica, con su programación.
 *
 * @param texto  vacío si no hay mensaje
 * @param desde  cuándo empieza a verse; null si se guardó sin programación
 * @param horas  horas que se ve; null si no caduca
 * @param hasta  cuándo deja de verse; null si no caduca
 */
public record MensajeGeneralDto(String texto, LocalDateTime desde, Integer horas, LocalDateTime hasta, Estado estado) {

    public enum Estado { SIN_MENSAJE, PROGRAMADO, VISIBLE, CADUCADO }
}
