package com.aljawas.backend.auth.util;

import com.auth0.jwt.JWT;
import com.auth0.jwt.JWTVerifier;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.exceptions.JWTVerificationException;
import com.auth0.jwt.interfaces.DecodedJWT;
import com.aljawas.backend.auth.dto.JwtPayload;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.security.interfaces.RSAPublicKey;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;

/**
 * Bean para verificar la firma RS256 y los claims de los JWT internos
 */
@ApplicationScoped
public class JwtValidator {
    
    private static final Logger log = LoggerFactory.getLogger(JwtValidator.class);

    private JWTVerifier verifier;

    @Inject
    public JwtValidator(
            @ConfigProperty(name = "aljawas.jwt.public-key-location",
                    defaultValue = "classpath:META-INF/resources/public-key.pem") String publicKeyLocation,
            @ConfigProperty(name = "aljawas.jwt.issuer", defaultValue = "aljawas-backend") String issuer,
            @ConfigProperty(name = "aljawas.jwt.audience", defaultValue = "aljawas-backend") String audience) {
        this(PemKeys.loadPublicKey(publicKeyLocation), issuer, audience);
    }

    JwtValidator(RSAPublicKey publicKey, String issuer, String audience) {
        this.verifier = JWT.require(Algorithm.RSA256(publicKey, null))
                .withIssuer(issuer)
                .withAudience(audience)
                .build();
    }

    /**
     * Verifica la firma, el emisor, la audiencia y la expiración, y retorna un JwtPayload
     *
     * @throws RuntimeException si el token no es válido
     */
    public JwtPayload parseAndValidate(String token) {
        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException("Token cannot be null or empty");
        }

        try {
            DecodedJWT jwt = verifier.verify(token);

            Map<String, Object> claims = new HashMap<>();
            jwt.getClaims().forEach((name, claim) -> claims.put(name, claim.as(Object.class)));

            return toPayload(claims);
        } catch (JWTVerificationException e) {
            log.warn("JWT rechazado: {}", e.getMessage());
            throw new RuntimeException("Failed to parse and validate JWT: " + e.getMessage(), e);
        }
    }

    private JwtPayload toPayload(Map<String, Object> claims) {
        JwtPayload payload = new JwtPayload();

        if (claims.get("sub") != null) {
            payload.sub = Integer.parseInt(claims.get("sub").toString());
        }

        payload.email = (String) claims.get("email");

        if (claims.get("local_id") != null) {
            payload.local_id = ((Number) claims.get("local_id")).intValue();
        }

        if (claims.get("es_god") != null) {
            payload.es_god = (Boolean) claims.get("es_god");
        }

        payload.permissions = new HashSet<>();
        if (claims.get("permissions") instanceof Collection<?> permissionsCollection) {
            permissionsCollection.forEach(permiso -> payload.permissions.add(permiso.toString()));
        }

        payload.dispositivo_id = (String) claims.get("dispositivo_id");

        if (claims.get("exp") != null) {
            payload.exp = ((Number) claims.get("exp")).longValue();
        }

        if (claims.get("iat") != null) {
            payload.iat = ((Number) claims.get("iat")).longValue();
        }

        return payload;
    }
}
