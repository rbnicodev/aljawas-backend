package com.aljawas.backend.auth.util;

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import com.aljawas.backend.auth.dto.JwtPayload;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.util.Base64;
import java.util.Date;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("JwtValidator Tests")
class JwtValidatorTest {

    private static final String ISSUER = "aljawas-backend";
    private static final String AUDIENCE = "aljawas-backend";

    private static KeyPair keyPair;
    private static KeyPair otherKeyPair;
    private static JwtValidator validator;

    @BeforeAll
    static void setUp() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        keyPair = generator.generateKeyPair();
        otherKeyPair = generator.generateKeyPair();
        validator = new JwtValidator((RSAPublicKey) keyPair.getPublic(), ISSUER, AUDIENCE);
    }

    private static String sign(RSAPrivateKey key, String issuer, String audience, Date expiresAt) {
        return JWT.create()
                .withIssuer(issuer)
                .withAudience(audience)
                .withSubject("1")
                .withClaim("email", "test@example.com")
                .withClaim("local_id", 1)
                .withClaim("es_god", false)
                .withClaim("permissions", List.of("users.listar"))
                .withClaim("dispositivo_id", "device123")
                .withIssuedAt(new Date())
                .withExpiresAt(expiresAt)
                .sign(Algorithm.RSA256(null, key));
    }

    private static Date oneHourFromNow() {
        return new Date(System.currentTimeMillis() + 3_600_000);
    }

    private static String validToken() {
        return sign((RSAPrivateKey) keyPair.getPrivate(), ISSUER, AUDIENCE, oneHourFromNow());
    }

    @Test
    @DisplayName("should map claims of a token signed with the trusted key")
    void acceptsValidToken() {
        JwtPayload payload = validator.parseAndValidate(validToken());

        assertEquals(1, payload.sub);
        assertEquals("test@example.com", payload.email);
        assertEquals(1, payload.local_id);
        assertFalse(payload.es_god);
        assertEquals(List.of("users.listar"), List.copyOf(payload.permissions));
        assertEquals("device123", payload.dispositivo_id);
        assertNotNull(payload.exp);
    }

    @Test
    @DisplayName("should reject a token signed with another key")
    void rejectsTokenSignedWithOtherKey() {
        String forged = sign((RSAPrivateKey) otherKeyPair.getPrivate(), ISSUER, AUDIENCE, oneHourFromNow());

        assertThrows(RuntimeException.class, () -> validator.parseAndValidate(forged));
    }

    @Test
    @DisplayName("should reject a token whose payload was altered after signing")
    void rejectsTamperedPayload() {
        String[] parts = validToken().split("\\.");
        String forgedPayload = Base64.getUrlEncoder().withoutPadding().encodeToString(
                "{\"sub\":\"1\",\"email\":\"admin@example.com\",\"local_id\":1,\"es_god\":true,\"permissions\":[\"users.listar\"],\"iss\":\"aljawas-backend\",\"aud\":\"aljawas-backend\",\"exp\":9999999999}"
                        .getBytes(StandardCharsets.UTF_8));
        String tampered = parts[0] + "." + forgedPayload + "." + parts[2];

        assertThrows(RuntimeException.class, () -> validator.parseAndValidate(tampered));
    }

    @Test
    @DisplayName("should reject an expired token")
    void rejectsExpiredToken() {
        String expired = sign((RSAPrivateKey) keyPair.getPrivate(), ISSUER, AUDIENCE,
                new Date(System.currentTimeMillis() - 60_000));

        assertThrows(RuntimeException.class, () -> validator.parseAndValidate(expired));
    }

    @Test
    @DisplayName("should reject a token with another issuer or audience")
    void rejectsWrongIssuerOrAudience() {
        RSAPrivateKey key = (RSAPrivateKey) keyPair.getPrivate();
        String wrongIssuer = sign(key, "otro-emisor", AUDIENCE, oneHourFromNow());
        String wrongAudience = sign(key, ISSUER, "otra-app", oneHourFromNow());

        assertThrows(RuntimeException.class, () -> validator.parseAndValidate(wrongIssuer));
        assertThrows(RuntimeException.class, () -> validator.parseAndValidate(wrongAudience));
    }

    @Test
    @DisplayName("should reject null, empty and malformed tokens")
    void rejectsInvalidInput() {
        assertThrows(RuntimeException.class, () -> validator.parseAndValidate(null));
        assertThrows(RuntimeException.class, () -> validator.parseAndValidate(""));
        assertThrows(RuntimeException.class, () -> validator.parseAndValidate("invalid.jwt"));
    }
}
