package com.aljawas.backend.auth.security;

import com.aljawas.backend.shared.security.TokensOpacos;
import jakarta.enterprise.context.ApplicationScoped;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Parámetro {@code state} del login OAuth (protección CSRF). Cada state es de un solo uso, caduca
 * a los {@link #VALIDEZ} y queda ligado al proveedor y al dispositivo que inició el login: un state
 * obtenido por un atacante no sirve para completar el login en el navegador de otra persona.
 * Vive en memoria; con varias instancias habría que moverlo a un almacén compartido.
 */
@ApplicationScoped
public class EstadosOAuth {

    static final Duration VALIDEZ = Duration.ofMinutes(10);
    static final int MAX_ESTADOS_ANTES_DE_PURGAR = 10_000;

    Clock reloj = Clock.systemUTC();

    private final Map<String, Pendiente> pendientes = new ConcurrentHashMap<>();

    private record Pendiente(String proveedor, String dispositivoId, Instant caduca) {
    }

    /** Crea un state para el login del proveedor iniciado desde el dispositivo. */
    public String emitir(String proveedor, String dispositivoId) {
        Instant ahora = reloj.instant();
        if (pendientes.size() > MAX_ESTADOS_ANTES_DE_PURGAR) {
            pendientes.values().removeIf(p -> !p.caduca().isAfter(ahora));
        }
        String state = TokensOpacos.generar();
        pendientes.put(state, new Pendiente(proveedor, dispositivoId, ahora.plus(VALIDEZ)));
        return state;
    }

    /**
     * Consume el state: true si lo emitimos para ese proveedor y dispositivo y no ha caducado.
     * Se elimina en cualquier caso, así que no se puede reintentar con el mismo.
     */
    public boolean consumir(String state, String proveedor, String dispositivoId) {
        if (state == null) {
            return false;
        }
        Pendiente pendiente = pendientes.remove(state);
        return pendiente != null
            && pendiente.caduca().isAfter(reloj.instant())
            && pendiente.proveedor().equals(proveedor)
            && Objects.equals(pendiente.dispositivoId(), dispositivoId);
    }

    int pendientesEnMemoria() {
        return pendientes.size();
    }
}
