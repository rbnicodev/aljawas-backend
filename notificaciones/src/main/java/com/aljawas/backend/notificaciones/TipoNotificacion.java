package com.aljawas.backend.notificaciones;

import com.aljawas.backend.auth.annotation.Permisos;

/** Qué se notifica. Cada dispositivo puede apagar los que no quiera; solo se le ofrecen los de sus permisos. */
public enum TipoNotificacion {

    /** Al socio: su reserva del local se ha aprobado, rechazado o cancelado, y el recordatorio de limpieza. */
    RESERVAS(Permisos.RESERVATIONS_CREAR),
    /** Últimas horas para apuntarse a un turno y cambios en los que ya tiene mesa. */
    MESAS(Permisos.MESAS_RESERVAR),
    /** Al socio: su gasto se ha aprobado o rechazado, y lo que debe cada mes. */
    PAGOS(null),
    /** Publicaciones nuevas del tablón. */
    TABLON(Permisos.NEWS_LISTAR),
    /** A quien aprueba: hay una reserva pendiente. */
    RESERVAS_POR_APROBAR(Permisos.RESERVATIONS_APROBAR),
    /** A tesorería: un socio comunica un gasto o toca pagar un gasto fijo. */
    PAGOS_POR_REVISAR(Permisos.PAYMENTS_PROCESAR);

    /** Quién puede recibirla; null = cualquier socio. */
    public final String permiso;

    TipoNotificacion(String permiso) {
        this.permiso = permiso;
    }
}
