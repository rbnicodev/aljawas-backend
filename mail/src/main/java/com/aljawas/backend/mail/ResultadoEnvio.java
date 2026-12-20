package com.aljawas.backend.mail;

/** Resultado de un envío de avisos por email a varios socios. */
public record ResultadoEnvio(int enviados, int fallidos) {

    public static final ResultadoEnvio NADA = new ResultadoEnvio(0, 0);

    public ResultadoEnvio mas(ResultadoEnvio otro) {
        return new ResultadoEnvio(enviados + otro.enviados, fallidos + otro.fallidos);
    }
}
