package com.aljawas.backend.notificaciones.dto;

import com.aljawas.backend.notificaciones.TipoNotificacion;

import java.util.List;

/**
 * Suscripción del navegador (PushSubscription) del usuario que llama.
 *
 * @param silenciados tipos que no quiere en este dispositivo; null = dejar los que tuviera
 */
public record DispositivoPushDto(String endpoint, String p256dh, String auth, List<TipoNotificacion> silenciados) {
}
