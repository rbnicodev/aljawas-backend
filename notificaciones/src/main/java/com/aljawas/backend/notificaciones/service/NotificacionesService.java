package com.aljawas.backend.notificaciones.service;

import com.aljawas.backend.notificaciones.Notificacion;
import com.aljawas.backend.notificaciones.TipoNotificacion;
import com.aljawas.backend.notificaciones.service.DispositivosPush.Destino;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.jboss.logging.Logger;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Envía notificaciones push a los móviles y navegadores que las han aceptado. Complementan a los emails, no los
 * sustituyen. Se mandan en segundo plano y nada de lo que falle aquí afecta a la operación que las provoca: hay que
 * llamarlo cuando ya está guardada (fuera de su transacción).
 */
@ApplicationScoped
public class NotificacionesService {

    private static final Logger LOG = Logger.getLogger(NotificacionesService.class);
    /** Si el móvil está apagado, el servicio la guarda este tiempo; después ya no interesa. */
    private static final Duration VALIDEZ = Duration.ofDays(2);

    @Inject
    ClavesPush claves;

    @Inject
    DispositivosPush dispositivos;

    @Inject
    ObjectMapper json;

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10))
        .followRedirects(HttpClient.Redirect.NEVER).build();

    public void aUsuario(Integer usuarioId, TipoNotificacion tipo, Notificacion n) {
        enSegundoPlano(() -> dispositivos.deUsuario(usuarioId, tipo), n);
    }

    /** A todos los del local con el permiso de ese tipo, menos a quien lo ha provocado. */
    public void aLocal(Integer localId, TipoNotificacion tipo, Integer menosUsuario, Notificacion n) {
        aLocal(localId, tipo, Set.of(menosUsuario), n);
    }

    public void aLocal(Integer localId, TipoNotificacion tipo, Set<Integer> menos, Notificacion n) {
        enSegundoPlano(() -> dispositivos.deLocal(localId, tipo, menos), n);
    }

    public boolean disponibles() {
        return claves.disponibles();
    }

    /** De prueba, a un solo dispositivo. Espera el resultado: false si el servicio no la ha aceptado. */
    public boolean probar(Integer usuarioId, String endpoint) {
        return claves.disponibles() && dispositivos.uno(usuarioId, endpoint).stream().anyMatch(d -> enviar(d,
            new Notificacion("Aljawas", "Las notificaciones funcionan en este dispositivo.", "/cuenta/notificaciones", "prueba")));
    }

    private void enSegundoPlano(Supplier<List<Destino>> destinos, Notificacion n) {
        if (!claves.disponibles()) {
            return;
        }
        try {
            // Se leen en el hilo de la petición; solo el envío va aparte
            List<Destino> lista = destinos.get();
            if (!lista.isEmpty()) {
                Thread.ofVirtual().name("push").start(() -> lista.forEach(d -> enviar(d, n)));
            }
        } catch (RuntimeException e) {
            LOG.errorf(e, "No se ha podido preparar la notificación «%s»", n.titulo());
        }
    }

    private boolean enviar(Destino d, Notificacion n) {
        try {
            URI uri = URI.create(d.endpoint());
            byte[] cuerpo = CifradoPush.cifrar(json.writeValueAsBytes(n), Base64.getUrlDecoder().decode(d.p256dh()),
                Base64.getUrlDecoder().decode(d.auth()));
            HttpResponse<String> r = http.send(HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(15))
                .header("Authorization", claves.autorizacion(uri.getScheme() + "://" + uri.getAuthority()))
                .header("Content-Encoding", "aes128gcm")
                .header("Content-Type", "application/octet-stream")
                .header("TTL", String.valueOf(VALIDEZ.toSeconds()))
                .header("Urgency", "high")
                .POST(HttpRequest.BodyPublishers.ofByteArray(cuerpo)).build(), HttpResponse.BodyHandlers.ofString());
            if (r.statusCode() == 404 || r.statusCode() == 410) {
                dispositivos.olvidar(d.id());
                return false;
            }
            if (r.statusCode() >= 300) {
                // La dirección del dispositivo no se registra: quien la tenga podría intentar usarla
                LOG.warnf("%s ha rechazado una notificación: %d %s", uri.getHost(), r.statusCode(), r.body());
                return false;
            }
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        } catch (Exception e) {
            LOG.warnf("No se ha podido enviar una notificación (dispositivo %d): %s", d.id(), e);
            return false;
        }
    }
}
