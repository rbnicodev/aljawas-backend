package com.aljawas.backend.auth.filter;

import com.aljawas.backend.auth.dto.JwtPayload;
import com.aljawas.backend.auth.util.JwtParser;
import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests para JwtFilter
 */
@DisplayName("JWT Filter Tests")
class JwtFilterTest {
    
    private String validJwt;
    
    @BeforeEach
    void setUp() {
        // Crear un JWT válido
        validJwt = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9." +
                "eyJzdWIiOjEsImVtYWlsIjoidGVzdEBleGFtcGxlLmNvbSIsImxvY2FsX2lkIjoxLCJlc19nb2QiOmZhbHNlLCJyb2xlcyI6W10sImRpc3Bvc2l0aXZvX2lkIjoiZGV2aWNlMTIzIiwiZXhwIjo5OTk5OTk5OTk5LCJpYXQiOjE2OTQ5MDAwMDB9." +
                "signature";
    }
    
    @Test
    @DisplayName("parseAndValidate should successfully parse a valid JWT")
    void testParseAndValidateValidJwt() {
        JwtPayload payload = JwtParser.parseAndValidate(validJwt);
        
        assertNotNull(payload);
        assertEquals(1, payload.sub);
        assertEquals("test@example.com", payload.email);
        assertEquals(1, payload.local_id);
        assertFalse(payload.es_god);
        assertEquals("device123", payload.dispositivo_id);
        assertNotNull(payload.exp);
    }
    
    @Test
    @DisplayName("parseAndValidate should throw exception for null token")
    void testParseAndValidateNullToken() {
        assertThrows(RuntimeException.class, () -> JwtParser.parseAndValidate(null));
    }
    
    @Test
    @DisplayName("parseAndValidate should throw exception for empty token")
    void testParseAndValidateEmptyToken() {
        assertThrows(RuntimeException.class, () -> JwtParser.parseAndValidate(""));
    }
    
    @Test
    @DisplayName("parseAndValidate should throw exception for expired token")
    void testParseAndValidateExpiredToken() {
        // JWT con exp en el pasado
        String expiredJwt = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9." +
                "eyJzdWIiOjEsImVtYWlsIjoidGVzdEBleGFtcGxlLmNvbSIsImxvY2FsX2lkIjoxLCJlc19nb2QiOmZhbHNlLCJyb2xlcyI6W10sImRpc3Bvc2l0aXZvX2lkIjoiZGV2aWNlMTIzIiwiZXhwIjoxLCJpYXQiOjE2OTQ5MDAwMDB9." +
                "signature";
        
        assertThrows(RuntimeException.class, () -> JwtParser.parseAndValidate(expiredJwt),
                "Should throw exception for expired token");
    }
    
    @Test
    @DisplayName("parseAndValidate should throw exception for malformed JWT")
    void testParseAndValidateMalformedJwt() {
        assertThrows(RuntimeException.class, () -> JwtParser.parseAndValidate("invalid.jwt"));
    }
    
    @Test
    @DisplayName("JwtSecurityContext should provide access to payload data")
    void testJwtSecurityContext() {
        JwtPayload payload = JwtParser.parseAndValidate(validJwt);
        JwtSecurityContext context = new JwtSecurityContext(payload);
        
        assertNotNull(context.getPayload());
        assertEquals("test@example.com", context.getUserPrincipal().getName());
        assertEquals(1, ((JwtSecurityContext.JwtPrincipal) context.getUserPrincipal()).getUserId());
        assertEquals(1, ((JwtSecurityContext.JwtPrincipal) context.getUserPrincipal()).getLocalId());
        assertFalse(((JwtSecurityContext.JwtPrincipal) context.getUserPrincipal()).isGod());
        assertEquals("JWT", context.getAuthenticationScheme());
    }
}
