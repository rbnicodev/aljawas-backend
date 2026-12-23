package com.aljawas.backend.auth.service;

import com.aljawas.backend.auth.model.RefreshToken;
import com.aljawas.backend.auth.model.SesionActiva;
import com.aljawas.backend.auth.util.PemKeys;
import com.aljawas.backend.shared.ajustes.Ajuste;
import com.aljawas.backend.shared.ajustes.Ajustes;
import com.aljawas.backend.shared.security.TokensOpacos;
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

    /**
     * Margen tras una rotación en el que presentar el token anterior se rechaza sin cerrar la sesión:
     * cubre dos refrescos simultáneos del mismo cliente (p. ej. varias pestañas).
     */
    static final long SEGUNDOS_GRACIA_ROTACION = 30;

    /** Resultado de un refresco: nuevo JWT y nuevo refresh token (el anterior deja de valer). */
    public record Refresco(String accessToken, String refreshToken) {
    }
    
    @Inject
    PermisosUsuarioService permisosUsuarioService;

    @Inject
    DatosUsuarioService datosUsuarioService;

    @Inject
    Ajustes ajustes;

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
     * Emite un refresh token para el dispositivo. En BBDD queda solo su hash;
     * el token en claro va en {@link RefreshToken#tokenEnClaro}.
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
        String enClaro = TokensOpacos.generar();
        refreshToken.token = TokensOpacos.hash(enClaro);
        refreshToken.tokenAnterior = null;
        refreshToken.rotadoEn = null;
        refreshToken.expiraEn = LocalDateTime.now().plusDays(ajustes.entero(Ajuste.DIAS_SESION));
        refreshToken.estActivo = true;

        refreshToken.persist();
        refreshToken.tokenEnClaro = enClaro;
        return refreshToken;
    }
    
    /**
     * Refresca el JWT y rota el refresh token: el presentado deja de valer y se devuelve uno nuevo.
     * Si se presenta un token ya rotado fuera del margen de gracia, se asume robado y se cierra la sesión del dispositivo.
     * No se revierte la transacción al rechazar, para que la revocación quede guardada.
     */
    @Transactional(dontRollbackOn = SecurityException.class)
    public Refresco refrescarJwt(String refreshTokenStr, String dispositivoId) {
        String hash = TokensOpacos.hash(refreshTokenStr);
        RefreshToken refreshToken = RefreshToken.findByHash(hash);

        if (refreshToken == null) {
            rechazarTokenRotado(hash);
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
        
        String nuevo = TokensOpacos.generar();
        LocalDateTime ahora = LocalDateTime.now();
        refreshToken.tokenAnterior = hash;
        refreshToken.token = TokensOpacos.hash(nuevo);
        refreshToken.rotadoEn = ahora;
        refreshToken.ultimoUsoEn = ahora;
        refreshToken.persist();

        String jwt = generarJwt(usuario.usuarioId(), usuario.email(), usuario.localId(), usuario.esGod(),
                permisosUsuarioService.permisosDe(usuario.usuarioId()), dispositivoId);
        return new Refresco(jwt, nuevo);
    }

    /** Si el hash es el de un token ya rotado, rechaza; fuera del margen de gracia además cierra la sesión. */
    private void rechazarTokenRotado(String hash) {
        RefreshToken rotado = RefreshToken.findByHashAnterior(hash);
        if (rotado == null) {
            return;
        }
        boolean enGracia = rotado.rotadoEn != null
                && rotado.rotadoEn.plusSeconds(SEGUNDOS_GRACIA_ROTACION).isAfter(LocalDateTime.now());
        if (enGracia) {
            throw new SecurityException("Refresh token ya usado");
        }
        log.warnf("Reutilización de un refresh token rotado (usuario %d, dispositivo %s): se cierra la sesión",
                rotado.usuarioId, rotado.dispositivoId);
        cerrarSesionDispositivo(rotado.usuarioId, rotado.dispositivoId);
        throw new SecurityException("Refresh token reutilizado: sesión cerrada");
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
        SesionActiva sesion = SesionActiva.findByDispositivo(dispositivoId);
        
        if (sesion == null) {
            sesion = new SesionActiva();
            sesion.dispositivoId = dispositivoId;
        }
        sesion.usuarioId = usuarioId;
        sesion.userAgent = userAgent;
        sesion.ipAddress = ipAddress;
        sesion.navegador = extraerNavegador(userAgent);
        sesion.sistemaOperativo = extraerSO(userAgent);
        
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
    public void revocarTodosLosTokensDelUsuario(Integer usuarioId) {
        List<RefreshToken> tokens = RefreshToken.find("usuarioId = ?1 AND estActivo = true", usuarioId).list();
        tokens.forEach(RefreshToken::revoke);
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
