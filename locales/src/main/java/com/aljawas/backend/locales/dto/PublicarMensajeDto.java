package com.aljawas.backend.locales.dto;

import java.time.LocalDateTime;

/**
 * Mensaje para todos.
 *
 * @param desde cuándo empieza a verse, en hora peninsular; sin ella, ya
 * @param horas horas que se ve contando desde entonces; sin ellas, no caduca
 */
public record PublicarMensajeDto(String texto, LocalDateTime desde, Integer horas) {
}
