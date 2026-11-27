package com.aljawas.backend.reservations;

import io.quarkus.test.common.QuarkusTestResourceLifecycleManager;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.util.Base64;
import java.util.Map;

/**
 * Genera un par RSA temporal para firmar y validar JWT en tests, sin claves versionadas en el repositorio.
 */
public class TestJwtKeys implements QuarkusTestResourceLifecycleManager {

    @Override
    public Map<String, String> start() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            KeyPair keyPair = generator.generateKeyPair();

            Path privateKey = Files.createTempFile("aljawas-test-private", ".pem");
            Path publicKey = Files.createTempFile("aljawas-test-public", ".pem");
            privateKey.toFile().deleteOnExit();
            publicKey.toFile().deleteOnExit();
            Files.writeString(privateKey, pem("PRIVATE KEY", keyPair.getPrivate().getEncoded()));
            Files.writeString(publicKey, pem("PUBLIC KEY", keyPair.getPublic().getEncoded()));

            return Map.of(
                    "aljawas.jwt.private-key-location", "file:" + privateKey,
                    "aljawas.jwt.public-key-location", "file:" + publicKey);
        } catch (Exception e) {
            throw new IllegalStateException("No se pudo generar el par de claves JWT de test", e);
        }
    }

    @Override
    public void stop() {
    }

    private static String pem(String tipo, byte[] der) {
        return "-----BEGIN " + tipo + "-----\n"
                + Base64.getMimeEncoder(64, "\n".getBytes()).encodeToString(der)
                + "\n-----END " + tipo + "-----\n";
    }
}
