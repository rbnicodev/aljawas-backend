package com.aljawas.backend.auth.service;

import com.aljawas.backend.auth.model.RefreshToken;
import com.aljawas.backend.auth.model.SesionActiva;
import com.aljawas.backend.auth.util.PemKeys;
import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;

@ApplicationScoped
public class JwtService {
    
    private static final Logger log = Logger.getLogger(JwtService.class);
    private static final long JWT_EXPIRY_MINUTES = 60;  // 1 hora
    private static final long REFRESH_TOKEN_EXPIRY_DAYS = 7;
    
    @Inject
    PermisosUsuarioService permisosUsuarioService;

    @Inject
    DatosUsuarioService datosUsuarioService;

    @ConfigProperty(name = "aljawas.jwt.key-id", defaultValue = "aljawas-key-1")
    String keyId;
    
    @ConfigProperty(name = "aljawas.jwt.issuer", defaultValue = "aljawas-backend")
    String issuer;
    
    @ConfigProperty(name = "aljawas.jwt.audience", defaultValue = "aljawas-backend")
    String audience;
    
    @ConfigProperty(name = "aljawas.jwt.private-key-location", defaultValue = "classpath:META-INF/resources/private-key.pem")
    String privateKeyLocation;
    
    private Algorithm signingAlgorithm;
    
    @PostConstruct
    void init() {
        signingAlgorithm = Algorithm.RSA256(null, PemKeys.loadPrivateKey(privateKeyLocation));
    }
    
    /**
     * Genera un JWT interno para un usuario autenticado
     */
    public String generarJwt(Integer usuarioId, String email, Integer localId, Boolean esGod, 
                             Set<String> permisos, String dispositivoId) {
        LocalDateTime ahora = LocalDateTime.now();
        LocalDateTime expiracion = ahora.plusMinutes(JWT_EXPIRY_MINUTES);
        
        try {
            return JWT.create()
                    .withIssuer(issuer)
                    .withSubject(usuarioId.toString())
                    .withClaim("usuario_id", usuarioId)
                    .withClaim("email", email)
                    .withClaim("local_id", localId)
                    .withClaim("es_god", esGod)
                    .withClaim("permissions", new ArrayList<>(permisos))
                    .withClaim("dispositivo_id", dispositivoId)
                    .withClaim("upn", email)
                    .withAudience(audience)
                    .withIssuedAt(new Date())
                    .withExpiresAt(new Date(expiracion.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()))
                    .withKeyId(keyId)
                    .sign(signingAlgorithm);
        } catch (Exception e) {
            log.error("Error generando JWT", e);
            throw new RuntimeException("Error generando JWT: " + e.getMessage(), e);
        }
    }
    
    /**
     * Genera un refresh token seguro
     */
    public RefreshToken generarRefreshToken(Integer usuarioId, String dispositivoId, 
                                           String userAgent, String ipAddress) {
        // La BD admite una única fila por (usuario, dispositivo), incluidas las revocadas: se reutiliza
        RefreshToken refreshToken = RefreshToken.find(
                "usuarioId = ?1 AND dispositivoId = ?2", usuarioId, dispositivoId).firstResult();
        if (refreshToken == null) {
            refreshToken = new RefreshToken();
            refreshToken.usuarioId = usuarioId;
            refreshToken.dispositivoId = dispositivoId;
        }
        refreshToken.userAgent = userAgent;
        refreshToken.ipAddress = ipAddress;
        refreshToken.token = generarTokenSeguro();
        refreshToken.expiraEn = LocalDateTime.now().plusDays(REFRESH_TOKEN_EXPIRY_DAYS);
        refreshToken.estActivo = true;

        refreshToken.persist();
        return refreshToken;
    }
    
    /**
     * Refresca un JWT usando un refresh token válido
     */
    @Transactional
    public String refrescarJwt(String refreshTokenStr, String dispositivoId) {
        RefreshToken refreshToken = RefreshToken.findByToken(refreshTokenStr);
        
        if (refreshToken == null) {
            throw new SecurityException("Refresh token inválido");
        }
        
        if (refreshToken.isExpired()) {
            refreshToken.revoke();
            throw new SecurityException("Refresh token expirado");
        }
        
        if (!Objects.equals(refreshToken.dispositivoId, dispositivoId)) {
            throw new SecurityException("Refresh token no pertenece a este dispositivo");
        }
        
        DatosUsuarioService.DatosUsuario usuario = datosUsuarioService.datosDe(refreshToken.usuarioId);
        if (usuario == null || !usuario.activo() || usuario.bloqueado()) {
            throw new SecurityException("Usuario no disponible");
        }
        
        refreshToken.ultimoUsoEn = LocalDateTime.now();
        refreshToken.persist();
        
        return generarJwt(usuario.usuarioId(), usuario.email(), usuario.localId(), usuario.esGod(),
                permisosUsuarioService.permisosDe(usuario.usuarioId()), dispositivoId);
    }
    
    /**
     * Cierra la sesión de un dispositivo: revoca sus refresh tokens y termina la sesión activa
     */
    @Transactional
    public void cerrarSesionDispositivo(Integer usuarioId, String dispositivoId) {
        List<RefreshToken> tokens = RefreshToken.find(
                "usuarioId = ?1 AND dispositivoId = ?2 AND estActivo = true", usuarioId, dispositivoId).list();
        tokens.forEach(RefreshToken::revoke);
        
        SesionActiva sesion = SesionActiva.findByUsuarioAndDispositivo(usuarioId, dispositivoId);
        if (sesion != null) {
            sesion.terminarSesion();
        }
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
