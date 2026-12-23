package com.aljawas.backend.notificaciones.dto;

import com.aljawas.backend.notificaciones.TipoNotificacion;

/** Un tipo de notificación que este usuario puede recibir y si lo tiene encendido en el dispositivo. */
public record PreferenciaPushDto(TipoNotificacion tipo, Boolean activa) {
}
