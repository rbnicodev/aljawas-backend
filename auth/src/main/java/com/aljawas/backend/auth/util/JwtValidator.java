package com.aljawas.backend.auth.util;

import com.aljawas.backend.auth.dto.JwtPayload;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.enterprise.context.ApplicationScoped;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Base64;
import java.util.Map;

/**
 * Bean para validar y parsear JWT en endpoints protegidos
 */
@ApplicationScoped
public class JwtValidator {
    
    private static final Logger log = LoggerFactory.getLogger(JwtValidator.class);
    private static final ObjectMapper mapper = new ObjectMapper();
    
    /**
     * Parsea y valida un JWT, retornando un JwtPayload
     */
    public JwtPayload parseAndValidate(String token) {
        try {
            if (token == null || token.isBlank()) {
                throw new IllegalArgumentException("Token cannot be null or empty");
            }
            
            Map<String, Object> claims = JwtParser.parseJwtClaims(token);
            
            // Validar expiración
            Long expiration = null;
            if (claims.containsKey("exp")) {
                Object expObj = claims.get("exp");
                if (expObj instanceof Number) {
                    expiration = ((Number) expObj).longValue();
                } else {
                    expiration = Long.parseLong(expObj.toString());
                }
                
                long currentTimeInSeconds = System.currentTimeMillis() / 1000;
                if (expiration < currentTimeInSeconds) {
                    log.error("JWT token has expired");
                    throw new RuntimeException("Token has expired");
                }
            }
            
            // Mapear claims a JwtPayload
            JwtPayload payload = new JwtPayload();
            
            if (claims.containsKey("sub")) {
                Object subObj = claims.get("sub");
                payload.sub = subObj instanceof Number ? 
                    ((Number) subObj).intValue() : 
                    Integer.parseInt(subObj.toString());
            }
            
            payload.email = (String) claims.get("email");
            
            if (claims.containsKey("local_id")) {
                Object localIdObj = claims.get("local_id");
                payload.local_id = localIdObj instanceof Number ? 
                    ((Number) localIdObj).intValue() : 
                    Integer.parseInt(localIdObj.toString());
            }
            
            if (claims.containsKey("es_god")) {
                Object godObj = claims.get("es_god");
                payload.es_god = godObj instanceof Boolean ? 
                    (Boolean) godObj : 
                    Boolean.parseBoolean(godObj.toString());
            }
            
            if (claims.containsKey("roles")) {
                @SuppressWarnings("unchecked")
                java.util.Collection<String> rolesCollection = 
                    (java.util.Collection<String>) claims.get("roles");
                payload.roles = rolesCollection != null ? 
                    new java.util.HashSet<>(rolesCollection) : 
                    new java.util.HashSet<>();
            }
            
            payload.dispositivo_id = (String) claims.get("dispositivo_id");
            payload.exp = expiration;
            
            if (claims.containsKey("iat")) {
                Object iatObj = claims.get("iat");
                payload.iat = iatObj instanceof Number ? 
                    ((Number) iatObj).longValue() : 
                    Long.parseLong(iatObj.toString());
            }
            
            log.debug("Successfully parsed and validated JWT for user: " + payload.sub);
            return payload;
            
        } catch (Exception e) {
            log.error("Error parsing and validating JWT", e);
            throw new RuntimeException("Failed to parse and validate JWT: " + e.getMessage(), e);
        }
    }
}
