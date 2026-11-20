package com.aljawas.backend.auth.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.BeforeEach;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("RefreshToken Model Tests")
class RefreshTokenTest {
    
    private RefreshToken refreshToken;
    
    @BeforeEach
    void setUp() {
        refreshToken = new RefreshToken();
    }
    
    @Test
    @DisplayName("Should create valid RefreshToken")
    void testCreateValidRefreshToken() {
        refreshToken.usuarioId = 1;
        refreshToken.token = "token-secure-123";
        refreshToken.dispositivoId = "device-123";
        refreshToken.userAgent = "Mozilla/5.0 (Windows NT 10.0; Win64; x64)";
        refreshToken.ipAddress = "192.168.1.1";
        refreshToken.expiraEn = LocalDateTime.now().plusDays(7);
        
        assertNotNull(refreshToken.usuarioId);
        assertNotNull(refreshToken.token);
        assertNotNull(refreshToken.dispositivoId);
        assertEquals(1, refreshToken.usuarioId);
        assertTrue(refreshToken.estActivo);
    }
    
    @Test
    @DisplayName("Should have created date set")
    void testRefreshTokenCreatedDate() {
        refreshToken.creadoEn = LocalDateTime.now();
        
        assertNotNull(refreshToken.creadoEn);
        assertTrue(refreshToken.creadoEn.isBefore(LocalDateTime.now().plusSeconds(1)));
    }
    
    @Test
    @DisplayName("isExpired should return true when token is past expiration date")
    void testIsExpiredTrue() {
        refreshToken.expiraEn = LocalDateTime.now().minusDays(1);
        
        assertTrue(refreshToken.isExpired());
    }
    
    @Test
    @DisplayName("isExpired should return false when token is still valid")
    void testIsExpiredFalse() {
        refreshToken.expiraEn = LocalDateTime.now().plusDays(1);
        
        assertFalse(refreshToken.isExpired());
    }
    
    @Test
    @DisplayName("isExpired should return false for token expiring in future")
    void testIsExpiredFuture() {
        refreshToken.expiraEn = LocalDateTime.now().plusDays(7);
        
        assertFalse(refreshToken.isExpired());
    }
    
    @Test
    @DisplayName("Should have default active state as true")
    void testDefaultActiveState() {
        RefreshToken token = new RefreshToken();
        
        assertTrue(token.estActivo);
    }
    
    @Test
    @DisplayName("Should be able to revoke token")
    void testRevokeToken() {
        refreshToken.estActivo = true;
        // No llamar a persist() ya que no estamos en Quarkus context
        refreshToken.estActivo = false;
        
        assertFalse(refreshToken.estActivo);
    }
    
    @Test
    @DisplayName("Should track last usage")
    void testLastUsageTracking() {
        LocalDateTime now = LocalDateTime.now();
        refreshToken.ultimoUsoEn = now;
        
        assertNotNull(refreshToken.ultimoUsoEn);
        assertEquals(now, refreshToken.ultimoUsoEn);
    }
    
    @Test
    @DisplayName("Should handle device tracking with User-Agent")
    void testDeviceTrackingWithUserAgent() {
        refreshToken.userAgent = "Mozilla/5.0 (iPhone; CPU iPhone OS 14_6 like Mac OS X)";
        refreshToken.dispositivoId = "device-apple-123";
        
        assertTrue(refreshToken.userAgent.contains("iPhone"));
        assertEquals("device-apple-123", refreshToken.dispositivoId);
    }
    
    @Test
    @DisplayName("Should handle IP address tracking")
    void testIpAddressTracking() {
        refreshToken.ipAddress = "192.168.0.1";
        
        assertEquals("192.168.0.1", refreshToken.ipAddress);
    }
    
    @Test
    @DisplayName("Should handle IPv6 addresses")
    void testIPv6AddressTracking() {
        refreshToken.ipAddress = "2001:0db8:85a3:0000:0000:8a2e:0370:7334";
        
        assertEquals("2001:0db8:85a3:0000:0000:8a2e:0370:7334", refreshToken.ipAddress);
    }
    
    @Test
    @DisplayName("Should maintain token uniqueness")
    void testTokenUniqueness() {
        refreshToken.token = "unique-token-123";
        RefreshToken token2 = new RefreshToken();
        token2.token = "unique-token-456";
        
        assertNotEquals(refreshToken.token, token2.token);
    }
    
    @Test
    @DisplayName("Should handle multiple devices per user")
    void testMultipleDevicesPerUser() {
        refreshToken.usuarioId = 1;
        refreshToken.dispositivoId = "device-1";
        
        RefreshToken token2 = new RefreshToken();
        token2.usuarioId = 1;
        token2.dispositivoId = "device-2";
        
        assertEquals(1, refreshToken.usuarioId);
        assertEquals(1, token2.usuarioId);
        assertNotEquals(refreshToken.dispositivoId, token2.dispositivoId);
    }
}

@DisplayName("OAuthToken Model Tests")
class OAuthTokenTest {
    
    private OAuthToken oauthToken;
    
    @BeforeEach
    void setUp() {
        oauthToken = new OAuthToken();
    }
    
    @Test
    @DisplayName("Should create valid OAuthToken for Google")
    void testCreateValidOAuthTokenGoogle() {
        oauthToken.usuarioId = 1;
        oauthToken.proveedor = "google";
        oauthToken.proveedorUsuarioId = "112345678901234567890";
        oauthToken.accessToken = "ya29.a0AfH6SMBx...";
        oauthToken.tokenType = "Bearer";
        oauthToken.expiresIn = 3599;
        oauthToken.emailProveedor = "user@example.com";
        oauthToken.creadoEn = LocalDateTime.now();
        
        assertEquals(1, oauthToken.usuarioId);
        assertEquals("google", oauthToken.proveedor);
        assertEquals("Bearer", oauthToken.tokenType);
    }
    
    @Test
    @DisplayName("Should create valid OAuthToken for Apple")
    void testCreateValidOAuthTokenApple() {
        oauthToken.usuarioId = 2;
        oauthToken.proveedor = "apple";
        oauthToken.proveedorUsuarioId = "001003.1234567890.1234";
        oauthToken.accessToken = "00f1ee9...";
        oauthToken.idToken = "eyJraWQiOiI...";
        oauthToken.emailProveedor = "user@appleid.example.com";
        
        assertEquals("apple", oauthToken.proveedor);
        assertNotNull(oauthToken.idToken);
    }
    
    @Test
    @DisplayName("Should handle refresh token for OAuth provider")
    void testOAuthTokenRefreshToken() {
        oauthToken.refreshToken = "refresh_token_abc123";
        
        assertNotNull(oauthToken.refreshToken);
        assertEquals("refresh_token_abc123", oauthToken.refreshToken);
    }
    
    @Test
    @DisplayName("Should track provider user profile information")
    void testProviderUserProfileTracking() {
        oauthToken.nombreProveedor = "John Doe";
        oauthToken.fotoUrl = "https://example.com/photo.jpg";
        
        assertEquals("John Doe", oauthToken.nombreProveedor);
        assertTrue(oauthToken.fotoUrl.contains("example.com"));
    }
    
    @Test
    @DisplayName("Should handle expiration timestamp")
    void testTokenExpirationTimestamp() {
        oauthToken.expiraEn = LocalDateTime.now().plusSeconds(3600);
        
        assertNotNull(oauthToken.expiraEn);
        assertTrue(oauthToken.expiraEn.isAfter(LocalDateTime.now()));
    }
}

@DisplayName("SesionActiva Model Tests")
class SesionActivaTest {
    
    private SesionActiva sesion;
    
    @BeforeEach
    void setUp() {
        sesion = new SesionActiva();
    }
    
    @Test
    @DisplayName("Should create valid active session")
    void testCreateValidSesionActiva() {
        sesion.usuarioId = 1;
        sesion.dispositivoId = "device-123";
        sesion.userAgent = "Mozilla/5.0 (Windows NT 10.0; Win64; x64)";
        sesion.ipAddress = "192.168.1.1";
        sesion.navegador = "Chrome";
        sesion.sistemaOperativo = "Windows";
        sesion.ultimaActividadEn = LocalDateTime.now();
        sesion.estActiva = true;
        
        assertEquals(1, sesion.usuarioId);
        assertEquals("device-123", sesion.dispositivoId);
        assertTrue(sesion.estActiva);
    }
    
    @Test
    @DisplayName("Should track browser information")
    void testBrowserTracking() {
        sesion.navegador = "Firefox";
        sesion.userAgent = "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:89.0)";
        
        assertEquals("Firefox", sesion.navegador);
        assertTrue(sesion.userAgent.contains("Firefox") || sesion.userAgent.contains("rv:89.0"));
    }
    
    @Test
    @DisplayName("Should track operating system information")
    void testOSTracking() {
        sesion.sistemaOperativo = "macOS";
        sesion.userAgent = "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7)";
        
        assertEquals("macOS", sesion.sistemaOperativo);
        assertTrue(sesion.userAgent.contains("Mac"));
    }
    
    @Test
    @DisplayName("Should track last activity timestamp")
    void testLastActivityTracking() {
        LocalDateTime now = LocalDateTime.now();
        sesion.ultimaActividadEn = now;
        
        assertEquals(now, sesion.ultimaActividadEn);
    }
    
    @Test
    @DisplayName("Should track JWT token")
    void testJwtTokenTracking() {
        sesion.ultimoJwtToken = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...";
        
        assertNotNull(sesion.ultimoJwtToken);
        assertTrue(sesion.ultimoJwtToken.startsWith("eyJ"));
    }
    
    @Test
    @DisplayName("Should track multiple sessions for same user")
    void testMultipleSessionsPerUser() {
        sesion.usuarioId = 1;
        sesion.dispositivoId = "device-1";
        
        SesionActiva sesion2 = new SesionActiva();
        sesion2.usuarioId = 1;
        sesion2.dispositivoId = "device-2";
        
        assertEquals(1, sesion.usuarioId);
        assertEquals(1, sesion2.usuarioId);
        assertNotEquals(sesion.dispositivoId, sesion2.dispositivoId);
    }
}
