package com.aljawas.backend.notificaciones.service;

import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.ApplicationScoped;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.interfaces.ECPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;

/**
 * Par de claves con el que el servidor se identifica ante Google, Apple o Mozilla (VAPID, RFC 8292). Las crea
 * deploy/claves-push.sh; sin ellas la app funciona igual, solo que no ofrece notificaciones.
 */
@ApplicationScoped
public class ClavesPush {

    private static final Logger LOG = Logger.getLogger(ClavesPush.class);
    private static final Base64.Encoder B64 = Base64.getUrlEncoder().withoutPadding();

    @ConfigProperty(name = "aljawas.push.claves-dir", defaultValue = "${user.home}/.config/aljawas/push")
    String carpeta;

    @ConfigProperty(name = "aljawas.frontend.base-url", defaultValue = "http://localhost:4321")
    String contacto;

    private PrivateKey privada;
    private String publica;

    @PostConstruct
    void cargar() {
        Path archivo = Path.of(carpeta, "push-private.pem");
        if (!Files.exists(archivo)) {
            LOG.info("Sin claves de notificaciones push: quedan desactivadas");
            return;
        }
        try {
            KeyFactory ec = KeyFactory.getInstance("EC");
            ECPublicKey clave = (ECPublicKey) ec.generatePublic(new X509EncodedKeySpec(pem(Path.of(carpeta, "push-public.pem"))));
            privada = ec.generatePrivate(new PKCS8EncodedKeySpec(pem(archivo)));
            publica = B64.encodeToString(CifradoPush.punto(clave));
        } catch (Exception e) {
            privada = null;
            LOG.error("No se han podido leer las claves de notificaciones push: quedan desactivadas", e);
        }
    }

    public boolean disponibles() {
        return privada != null;
    }

    /** Clave pública como la pide PushManager.subscribe; null si no hay. */
    public String publica() {
        return publica;
    }

    /** Cabecera Authorization para el servicio de notificaciones de ese origen (https://host). */
    String autorizacion(String origen) throws GeneralSecurityException {
        long caduca = Instant.now().plus(Duration.ofHours(12)).getEpochSecond();
        String datos = base64("{\"typ\":\"JWT\",\"alg\":\"ES256\"}") + "."
            + base64("{\"aud\":\"" + origen + "\",\"exp\":" + caduca + ",\"sub\":\"" + contacto + "\"}");
        Signature firma = Signature.getInstance("SHA256withECDSAinP1363Format");
        firma.initSign(privada);
        firma.update(datos.getBytes(StandardCharsets.US_ASCII));
        return "vapid t=" + datos + "." + B64.encodeToString(firma.sign()) + ", k=" + publica;
    }

    private static String base64(String texto) {
        return B64.encodeToString(texto.getBytes(StandardCharsets.UTF_8));
    }

    private static byte[] pem(Path archivo) throws java.io.IOException {
        return Base64.getMimeDecoder().decode(Files.readString(archivo).replaceAll("-----[A-Z ]+-----", ""));
    }
}
