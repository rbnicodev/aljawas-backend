package com.aljawas.backend.auth.util;

import com.aljawas.backend.auth.dto.JwtPayload;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Base64;
import java.util.Map;

/**
 * Utilidad para parsear JWT sin validación de firma
 * Usada para leer claims de tokens de proveedores (Apple id_token, etc)
 * 
 * IMPORTANTE: Esto es solo para leer el contenido del JWT,
 * NO para validación de seguridad. Siempre validar la firma con el proveedor.
 */
public class JwtParser {
    
    private static final Logger log = LoggerFactory.getLogger(JwtParser.class);
    private static final ObjectMapper mapper = new ObjectMapper();
    
    /**
     * Parsea un JWT y retorna los claims sin validación de firma
     * 
     * @param token JWT token (formato: header.payload.signature)
     * @return Mapa de claims
     */
    public static Map<String, Object> parseJwtClaims(String token) {
        try {
            if (token == null || token.isBlank()) {
                throw new IllegalArgumentException("Token cannot be null or empty");
            }
            
            String[] parts = token.split("\\.");
            if (parts.length != 3) {
                throw new IllegalArgumentException("Invalid JWT format: expected 3 parts");
            }
            
            // Decodificar payload (segunda parte)
            String payload = new String(Base64.getUrlDecoder().decode(addPadding(parts[1])));
            
            @SuppressWarnings("unchecked")
            Map<String, Object> claims = mapper.readValue(payload, Map.class);
            
            log.debug("Successfully parsed JWT claims");
            return claims;
            
        } catch (Exception e) {
            log.error("Error parsing JWT", e);
            throw new RuntimeException("Failed to parse JWT: " + e.getMessage(), e);
        }
    }
    
    /**
     * Obtiene un claim específico del JWT
     */
    public static Object getClaim(String token, String claimName) {
        Map<String, Object> claims = parseJwtClaims(token);
        return claims.get(claimName);
    }
    
    /**
     * Obtiene un claim como String
     */
    public static String getClaimAsString(String token, String claimName) {
        Object claim = getClaim(token, claimName);
        return claim != null ? claim.toString() : null;
    }
    
    /**
     * Decodificar header del JWT
     */
    public static Map<String, Object> parseJwtHeader(String token) {
        try {
            if (token == null || token.isBlank()) {
                throw new IllegalArgumentException("Token cannot be null or empty");
            }
            
            String[] parts = token.split("\\.");
            if (parts.length != 3) {
                throw new IllegalArgumentException("Invalid JWT format: expected 3 parts");
            }
            
            // Decodificar header (primera parte)
            String header = new String(Base64.getUrlDecoder().decode(addPadding(parts[0])));
            
            @SuppressWarnings("unchecked")
            Map<String, Object> headerData = mapper.readValue(header, Map.class);
            
            log.debug("Successfully parsed JWT header");
            return headerData;
            
        } catch (Exception e) {
            log.error("Error parsing JWT header", e);
            throw new RuntimeException("Failed to parse JWT header: " + e.getMessage(), e);
        }
    }
    
    /**
     * Agrega padding al string Base64 URL-safe si es necesario
     */
    private static String addPadding(String input) {
        int padding = 4 - (input.length() % 4);
        if (padding != 4) {
            input += "=".repeat(padding);
        }
        return input;
    }
    
    /**
     * Parsea y valida un JWT, retornando un JwtPayload
     */
    public static JwtPayload parseAndValidate(String token) {
        try {
            if (token == null || token.isBlank()) {
                throw new IllegalArgumentException("Token cannot be null or empty");
            }
            
            Map<String, Object> claims = parseJwtClaims(token);
            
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
            
            log.debug("Successfully parsed and validated JWT for user: {}", payload.sub);
            return payload;
            
        } catch (Exception e) {
            log.error("Error parsing and validating JWT", e);
            throw new RuntimeException("Failed to parse and validate JWT: " + e.getMessage(), e);
        }
    }
}
