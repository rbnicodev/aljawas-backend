package com.aljawas.backend.auth.util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;

import java.util.Base64;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class JwtParserTest {
    
    private String validJwt;
    private String invalidJwt;
    
    @BeforeEach
    void setUp() {
        // JWT válido con estructura correcta
        // Header: {"alg":"HS256","typ":"JWT"}
        // Payload: {"sub":"user123","email":"test@example.com","exp":9999999999}
        validJwt = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9." +
                "eyJzdWIiOiJ1c2VyMTIzIiwiZW1haWwiOiJ0ZXN0QGV4YW1wbGUuY29tIiwiZXhwIjo5OTk5OTk5OTk5fQ." +
                "TJVA95OrM7E2cBab30RMHrHDcEfxjoYZgeFONFh7HgQ";
        
        // JWT con estructura inválida
        invalidJwt = "invalid.jwt.format.too.many";
    }
    
    @Test
    void testParseJwtClaimsValid() {
        Map<String, Object> claims = JwtParser.parseJwtClaims(validJwt);
        
        assertNotNull(claims);
        assertEquals("user123", claims.get("sub"));
        assertEquals("test@example.com", claims.get("email"));
        assertEquals(9999999999L, claims.get("exp"));
    }
    
    @Test
    void testParseJwtClaimsNullToken() {
        assertThrows(Exception.class, () -> {
            JwtParser.parseJwtClaims(null);
        });
    }
    
    @Test
    void testParseJwtClaimsEmptyToken() {
        assertThrows(Exception.class, () -> {
            JwtParser.parseJwtClaims("");
        });
    }
    
    @Test
    void testParseJwtClaimsInvalidFormat() {
        assertThrows(Exception.class, () -> {
            JwtParser.parseJwtClaims("invalid.jwt");
        });
    }
    
    @Test
    void testParseJwtClaimsMalformedPayload() {
        // JWT con payload que no es JSON válido
        String malformedJwt = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9." +
                "aW52YWxpZGpzb24=" + // "invalidjson" en base64
                "TJVA95OrM7E2cBab30RMHrHDcEfxjoYZgeFONFh7HgQ";
        
        assertThrows(RuntimeException.class, () -> {
            JwtParser.parseJwtClaims(malformedJwt);
        });
    }
    
    @Test
    void testGetClaimAsString() {
        String email = JwtParser.getClaimAsString(validJwt, "email");
        assertEquals("test@example.com", email);
    }
    
    @Test
    void testGetClaimAsStringMissing() {
        String claim = JwtParser.getClaimAsString(validJwt, "nonexistent");
        assertNull(claim);
    }
    
    @Test
    void testGetClaim() {
        Object sub = JwtParser.getClaim(validJwt, "sub");
        assertEquals("user123", sub);
    }
    
    @Test
    void testParseJwtHeader() {
        Map<String, Object> header = JwtParser.parseJwtHeader(validJwt);
        
        assertNotNull(header);
        assertEquals("HS256", header.get("alg"));
        assertEquals("JWT", header.get("typ"));
    }
    
    @Test
    void testParseJwtHeaderInvalidFormat() {
        assertThrows(Exception.class, () -> {
            JwtParser.parseJwtHeader("invalid.jwt");
        });
    }
    
    @Test
    void testJwtWithoutPadding() {
        // Algunos JWTs no tienen padding completo en base64
        // Este test verifica que se manejar correctamente
        String jwtNoPadding = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9." +
                "eyJzdWIiOiJ1c2VyMTIzIiwiZW1haWwiOiJ0ZXN0QGV4YW1wbGUuY29tIn0." +
                "SflKxwRJSMeKKF2QT4fwpMeJf36POk6yJV_adQssw5c";
        
        Map<String, Object> claims = JwtParser.parseJwtClaims(jwtNoPadding);
        assertNotNull(claims);
        assertEquals("user123", claims.get("sub"));
    }
    
    @Test
    void testJwtWithSpecialCharactersInPayload() {
        // JWT con caracteres especiales en claims
        String jwtWithSpecial = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9." +
                "eyJzdWIiOiJ1c2VyLTEyMyIsImVtYWlsIjoidGVzdCtzdWJAbGQuY29tIiwibmFtZSI6IkpvaG4gRG9lIn0." +
                "TJVA95OrM7E2cBab30RMHrHDcEfxjoYZgeFONFh7HgQ";
        
        Map<String, Object> claims = JwtParser.parseJwtClaims(jwtWithSpecial);
        assertEquals("user-123", claims.get("sub"));
        assertEquals("test+sub@ld.com", claims.get("email"));
        assertEquals("John Doe", claims.get("name"));
    }
}
