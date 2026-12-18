package com.aljawas.backend.auth.service;

import com.aljawas.backend.auth.model.TokenContrasena;
import com.aljawas.backend.mail.EmailService;
import com.aljawas.backend.shared.security.PasswordHasher;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;

/**
 * Enlaces de un solo uso para establecer la contraseña tras el alta o recuperarla.
 * El token en claro solo viaja por email; en BBDD se guarda su hash SHA-256.
 */
@ApplicationScoped
public class TokenContrasenaService {

    static final String CLAVE_HORAS_VALIDEZ = "usuarios.horas_validez_enlace_contrasena";
    // Mismo valor que ParametrosPorDefecto: auth no puede depender de parametros (ciclo de módulos).
    static final int HORAS_VALIDEZ_POR_DEFECTO = 168;

    private static final SecureRandom RANDOM = new SecureRandom();

    @Inject
    EntityManager em;

    @Inject
    EmailService emailService;

    @Inject
    JwtService jwtService;

    @ConfigProperty(name = "aljawas.frontend.base-url", defaultValue = "http://localhost:4321")
    String frontendBaseUrl;

    /**
     * Envía el enlace de alta al usuario recién creado. Si el email falla se revierte el token.
     */
    @Transactional
    public void enviarEnlaceAlta(Integer usuarioId, String nombre, String email, Integer localId) {
        String token = crearToken(usuarioId, localId);
        String enlace = enlace(token);
        emailService.enviar(email,
            "Bienvenido a Aljawas: establece tu contraseña",
            "<p>Hola " + escapar(nombre) + ", se ha creado tu cuenta en Aljawas.</p>"
                + "<p>Para acceder, establece tu contraseña en el siguiente enlace:</p>"
                + "<p><a href=\"" + enlace + "\">Establecer contraseña</a></p>"
                + "<p>El enlace caduca en " + horasValidez(localId) + " horas.</p>",
            "Hola " + nombre + ", se ha creado tu cuenta en Aljawas.\n"
                + "Para acceder, establece tu contraseña en: " + enlace + "\n"
                + "El enlace caduca en " + horasValidez(localId) + " horas.");
    }

    /**
     * Envía el enlace de recuperación si el email pertenece a un usuario activo.
     * No informa si el email existe: el llamador responde siempre igual.
     */
    @Transactional
    public void solicitarRecuperacion(String email) {
        if (email == null || email.isBlank()) {
            return;
        }
        List<?> filas = em.createNativeQuery(
                "SELECT id, nombre, local_id FROM usuarios WHERE email = :email AND activo = true")
            .setParameter("email", email.trim())
            .getResultList();
        if (filas.isEmpty()) {
            return;
        }
        Object[] fila = (Object[]) filas.get(0);
        Integer usuarioId = ((Number) fila[0]).intValue();
        String nombre = (String) fila[1];
        Integer localId = fila[2] == null ? null : ((Number) fila[2]).intValue();

        em.createNativeQuery("UPDATE usuarios SET requiere_cambio_contraseña = true WHERE id = :usuarioId")
            .setParameter("usuarioId", usuarioId)
            .executeUpdate();
        String token = crearToken(usuarioId, localId);
        String enlace = enlace(token);
        emailService.enviar(email.trim(),
            "Recuperación de contraseña de Aljawas",
            "<p>Hola " + escapar(nombre) + ", hemos recibido una solicitud para restablecer tu contraseña.</p>"
                + "<p><a href=\"" + enlace + "\">Restablecer contraseña</a></p>"
                + "<p>El enlace caduca en " + horasValidez(localId) + " horas. "
                + "Si no lo has solicitado, ignora este mensaje.</p>",
            "Hola " + nombre + ", hemos recibido una solicitud para restablecer tu contraseña.\n"
                + "Restablécela en: " + enlace + "\n"
                + "El enlace caduca en " + horasValidez(localId) + " horas. "
                + "Si no lo has solicitado, ignora este mensaje.");
    }

    /**
     * Establece la nueva contraseña si el token existe, no se ha usado y no ha caducado.
     * Levanta el bloqueo temporal por intentos fallidos, porque el usuario ha demostrado acceso al email.
     * No levanta el bloqueo manual de un administrador.
     */
    @Transactional
    public boolean restablecer(String token, String passwordNueva) {
        if (token == null || token.isBlank()) {
            return false;
        }
        TokenContrasena registro = TokenContrasena.buscarPorHash(sha256(token));
        if (registro == null || registro.usadoEn != null
            || registro.expiraEn.isBefore(LocalDateTime.now())) {
            return false;
        }
        int actualizados = em.createNativeQuery("""
                        UPDATE usuarios SET contrasena_hash = :hash, requiere_cambio_contraseña = false,
                            intentos_fallidos_login = 0, bloqueado_hasta = NULL
                        WHERE id = :usuarioId AND activo = true
                        """)
            .setParameter("hash", PasswordHasher.hash(passwordNueva))
            .setParameter("usuarioId", registro.usuarioId)
            .executeUpdate();
        if (actualizados == 0) {
            return false;
        }
        registro.usadoEn = LocalDateTime.now();
        // Cierra la sesión en todos los dispositivos: el acceso anterior pudo quedar comprometido.
        jwtService.terminarTodasLasSesionesDelUsuario(registro.usuarioId);
        jwtService.revocarTodosLosTokelsDelUsuario(registro.usuarioId);
        return true;
    }

    /**
     * Invalida los enlaces pendientes del usuario y crea uno nuevo. Devuelve el token en claro.
     */
    private String crearToken(Integer usuarioId, Integer localId) {
        em.createNativeQuery("DELETE FROM tokens_contrasena WHERE usuario_id = :usuarioId AND usado_en IS NULL")
            .setParameter("usuarioId", usuarioId)
            .executeUpdate();
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        TokenContrasena registro = new TokenContrasena();
        registro.usuarioId = usuarioId;
        registro.tokenHash = sha256(token);
        registro.expiraEn = LocalDateTime.now().plusHours(horasValidez(localId));
        registro.persist();
        return token;
    }

    private int horasValidez(Integer localId) {
        if (localId == null) {
            return HORAS_VALIDEZ_POR_DEFECTO;
        }
        List<?> filas = em.createNativeQuery(
                "SELECT valor FROM parametros WHERE local_id = :localId AND clave = :clave")
            .setParameter("localId", localId)
            .setParameter("clave", CLAVE_HORAS_VALIDEZ)
            .getResultList();
        return filas.isEmpty() ? HORAS_VALIDEZ_POR_DEFECTO : Integer.parseInt((String) filas.get(0));
    }

    private String enlace(String token) {
        return frontendBaseUrl + "/restablecer-contrasena?token=" + token;
    }

    static String sha256(String valor) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(valor.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 no disponible", e);
        }
    }

    private static String escapar(String texto) {
        return texto == null ? "" : texto.replace("&", "&amp;").replace("<", "&lt;")
            .replace(">", "&gt;").replace("\"", "&quot;");
    }
}
