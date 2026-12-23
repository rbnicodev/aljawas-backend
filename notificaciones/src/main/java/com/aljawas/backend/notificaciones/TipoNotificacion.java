package com.aljawas.backend.notificaciones;

import com.aljawas.backend.auth.annotation.Permisos;

/** Qué se notifica. Cada dispositivo puede apagar los que no quiera; solo se le ofrecen los de sus permisos. */
public enum TipoNotificacion {

    /** Al socio: su reserva se ha aprobado, rechazado o cancelado. */
    RESERVAS(Permisos.RESERVATIONS_CREAR),
    /** Publicaciones nuevas del tablón. */
    TABLON(Permisos.NEWS_LISTAR),
    /** A quien aprueba: hay una reserva pendiente. */
    RESERVAS_POR_APROBAR(Permisos.RESERVATIONS_APROBAR),
    /** A tesorería: un socio comunica un gasto o toca pagar un gasto fijo. */
    PAGOS_POR_REVISAR(Permisos.PAYMENTS_PROCESAR);

    public final String permiso;

    TipoNotificacion(String permiso) {
        this.permiso = permiso;
    }
}
