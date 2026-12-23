package com.aljawas.backend.auth.security;

import com.aljawas.backend.shared.ajustes.Ajuste;
import com.aljawas.backend.shared.ajustes.Ajustes;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Límite de peticiones por clave (IP, email...) en ventanas fijas de tiempo, para los endpoints
 * públicos de autenticación. Vive en memoria: con varias instancias del backend cada una cuenta
 * por separado, así que entonces habría que moverlo a un almacén compartido.
 */
@ApplicationScoped
public class LimitadorPeticiones {

    /** Por encima de este número de claves se purgan las ventanas caducadas. */
    static final int MAX_CLAVES_ANTES_DE_PURGAR = 10_000;

    @Inject
    Ajustes ajustes;

    Clock reloj = Clock.systemUTC();

    private final Map<String, Ventana> ventanas = new ConcurrentHashMap<>();

    private record Ventana(Instant fin, int peticiones) {
    }

    /**
     * Registra una petición de la IP (y del email, si se indica) para la operación dada.
     * Devuelve cero si se permite, o el tiempo que falta para poder reintentar si se ha superado el límite.
     */
    public Duration registrar(String operacion, String ip, String email) {
        Duration esperaIp = registrar(operacion + ":ip:" + ip, ajustes.entero(Ajuste.LIMITE_POR_IP));
        Duration esperaEmail = email == null || email.isBlank()
            ? Duration.ZERO
            : registrar(operacion + ":email:" + email.trim().toLowerCase(), ajustes.entero(Ajuste.LIMITE_POR_EMAIL));
        return esperaIp.compareTo(esperaEmail) >= 0 ? esperaIp : esperaEmail;
    }

    Duration registrar(String clave, int maximo) {
        Instant ahora = reloj.instant();
        if (ventanas.size() > MAX_CLAVES_ANTES_DE_PURGAR) {
            ventanas.values().removeIf(v -> !v.fin().isAfter(ahora));
        }
        // Se lee fuera de compute: dentro no debe haber accesos a la BBDD
        Duration duracion = Duration.ofMinutes(ajustes.entero(Ajuste.LIMITE_VENTANA_MINUTOS));
        Ventana ventana = ventanas.compute(clave, (k, actual) ->
            actual == null || !actual.fin().isAfter(ahora)
                ? new Ventana(ahora.plus(duracion), 1)
                : new Ventana(actual.fin(), actual.peticiones() + 1));
        return ventana.peticiones() > maximo ? Duration.between(ahora, ventana.fin()) : Duration.ZERO;
    }

    int clavesEnMemoria() {
        return ventanas.size();
    }
}
