package com.aljawas.backend.auth.service;

import com.aljawas.backend.auth.model.RefreshToken;
import com.aljawas.backend.auth.model.SesionActiva;
import io.smallrye.jwt.build.Jwt;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.eclipse.microprofile.jwt.JsonWebToken;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;

@ApplicationScoped
public class JwtService {
    
    private static final long JWT_EXPIRY_MINUTES = 60;  // 1 hora
    private static final long REFRESH_TOKEN_EXPIRY_DAYS = 7;
    
    @ConfigProperty(name = "quarkus.smallrye-jwt.sign.key-id", defaultValue = "aljawas-key-1")
    String keyId;
    
    @ConfigProperty(name = "quarkus.oidc.token.audience", defaultValue = "aljawas-backend")
    String audience;
    
    @Inject
    JsonWebToken jwt;
    
    /**
     * Genera un JWT interno para un usuario autenticado
     */
    public String generarJwt(Integer usuarioId, String email, Integer localId, Boolean esGod, 
                             Set<String> roles, String dispositivoId) {
        LocalDateTime ahora = LocalDateTime.now();
        LocalDateTime expiracion = ahora.plusMinutes(JWT_EXPIRY_MINUTES);
        
        Instant instant = expiracion.atZone(ZoneId.systemDefault()).toInstant();
        
        return Jwt.issuer("aljawas-backend")
                .subject(usuarioId.toString())
                .upn(email)
                .claim("usuario_id", usuarioId)
                .claim("email", email)
                .claim("local_id", localId)
                .claim("es_god", esGod)
                .claim("roles", roles)
                .claim("dispositivo_id", dispositivoId)
                .expiresAt(instant)
                .issuedAt(Instant.now())
                .audience(audience)
                .sign();
    }
    
    /**
     * Genera un refresh token seguro
     */
    public RefreshToken generarRefreshToken(Integer usuarioId, String dispositivoId, 
                                           String userAgent, String ipAddress) {
        RefreshToken refreshToken = new RefreshToken();
        refreshToken.usuarioId = usuarioId;
        refreshToken.dispositivoId = dispositivoId;
        refreshToken.userAgent = userAgent;
        refreshToken.ipAddress = ipAddress;
        refreshToken.token = generarTokenSeguro();
        refreshToken.expiraEn = LocalDateTime.now().plusDays(REFRESH_TOKEN_EXPIRY_DAYS);
        
        refreshToken.persist();
        return refreshToken;
    }
    
    /**
     * Refresca un JWT usando un refresh token válido
     */
    public String refrescarJwt(String refreshTokenStr, String dispositivoId, String userAgent, 
                               String ipAddress, Integer usuarioId, String email, Integer localId, 
                               Boolean esGod, Set<String> roles) {
        RefreshToken refreshToken = RefreshToken.findByToken(refreshTokenStr);
        
        if (refreshToken == null) {
            throw new SecurityException("Refresh token inválido");
        }
        
        if (refreshToken.isExpired()) {
            refreshToken.revoke();
            throw new SecurityException("Refresh token expirado");
        }
        
        if (!refreshToken.usuarioId.equals(usuarioId)) {
            throw new SecurityException("Refresh token no pertenece a este usuario");
        }
        
        // Actualizar última actividad
        refreshToken.ultimoUsoEn = LocalDateTime.now();
        refreshToken.persist();
        
        // Generar nuevo JWT
        return generarJwt(usuarioId, email, localId, esGod, roles, dispositivoId);
    }
    
    /**
     * Crea o actualiza una sesión activa
     */
    public SesionActiva crearSesion(Integer usuarioId, String dispositivoId, String userAgent, 
                                    String ipAddress, String jwtToken) {
        SesionActiva sesion = SesionActiva.findByUsuarioAndDispositivo(usuarioId, dispositivoId);
        
        if (sesion == null) {
            sesion = new SesionActiva();
            sesion.usuarioId = usuarioId;
            sesion.dispositivoId = dispositivoId;
            sesion.userAgent = userAgent;
            sesion.ipAddress = ipAddress;
            sesion.navegador = extraerNavegador(userAgent);
            sesion.sistemaOperativo = extraerSO(userAgent);
        }
        
        sesion.ultimaActividadEn = LocalDateTime.now();
        sesion.ultimoJwtToken = jwtToken;
        sesion.estActiva = true;
        sesion.persist();
        
        return sesion;
    }
    
    /**
     * Termina todas las sesiones de un usuario
     */
    public void terminarTodasLasSesionesDelUsuario(Integer usuarioId) {
        List<SesionActiva> sesiones = SesionActiva.find("usuarioId = ?1 AND estActiva = true", usuarioId).list();
        sesiones.forEach(SesionActiva::terminarSesion);
    }
    
    /**
     * Revoca todos los refresh tokens de un usuario
     */
    public void revocarTodosLosTokelsDelUsuario(Integer usuarioId) {
        List<RefreshToken> tokens = RefreshToken.find("usuarioId = ?1 AND estActivo = true", usuarioId).list();
        tokens.forEach(RefreshToken::revoke);
    }
    
    /**
     * Genera un token seguro aleatorio
     */
    private String generarTokenSeguro() {
        return UUID.randomUUID().toString() + "-" + System.currentTimeMillis();
    }
    
    private String extraerNavegador(String userAgent) {
        if (userAgent == null) return "Unknown";
        if (userAgent.contains("Chrome")) return "Chrome";
        if (userAgent.contains("Firefox")) return "Firefox";
        if (userAgent.contains("Safari")) return "Safari";
        if (userAgent.contains("Edge")) return "Edge";
        return "Unknown";
    }
    
    private String extraerSO(String userAgent) {
        if (userAgent == null) return "Unknown";
        if (userAgent.contains("Windows")) return "Windows";
        if (userAgent.contains("Mac")) return "macOS";
        if (userAgent.contains("Linux")) return "Linux";
        if (userAgent.contains("Android")) return "Android";
        if (userAgent.contains("iPhone") || userAgent.contains("iPad")) return "iOS";
        return "Unknown";
    }
}
