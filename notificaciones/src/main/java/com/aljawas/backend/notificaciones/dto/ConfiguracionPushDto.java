package com.aljawas.backend.notificaciones.dto;

/** @param clavePublica la que pide el navegador para suscribirse; null si el servidor no tiene notificaciones */
public record ConfiguracionPushDto(Boolean disponible, String clavePublica) {
}
