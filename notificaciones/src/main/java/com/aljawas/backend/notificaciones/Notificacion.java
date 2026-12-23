package com.aljawas.backend.notificaciones;

/**
 * Lo que se ve en el móvil.
 *
 * @param ruta     pantalla de la app que se abre al tocarla (p. ej. /reservas)
 * @param etiqueta una notificación nueva con la misma etiqueta sustituye a la anterior en vez de acumularse
 */
public record Notificacion(String titulo, String texto, String ruta, String etiqueta) {

    private static final int MAX_TEXTO = 200;

    public Notificacion {
        texto = texto.length() <= MAX_TEXTO ? texto : texto.substring(0, MAX_TEXTO - 1) + "…";
    }
}
