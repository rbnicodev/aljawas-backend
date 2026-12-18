package com.aljawas.backend.auth.service;

import com.aljawas.backend.auth.dto.LoginResponse;
import com.aljawas.backend.auth.model.RefreshToken;
import com.aljawas.backend.shared.security.PasswordHasher;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Login con email y contraseña, y cambio de contraseña.
 * Tras {@code aljawas.auth.max-intentos-fallidos} fallos consecutivos la cuenta queda bloqueada
 * durante {@code aljawas.auth.minutos-bloqueo} minutos. El bloqueo manual de un administrador
 * ({@code usuarios.bloqueado}) no caduca.
 */
@ApplicationScoped
public class PasswordAuthService {

    @ConfigProperty(name = "aljawas.auth.max-intentos-fallidos", defaultValue = "5")
    int maxIntentosFallidos;

    @ConfigProperty(name = "aljawas.auth.minutos-bloqueo", defaultValue = "15")
    int minutosBloqueo;

    @Inject
    EntityManager em;

    @Inject
    JwtService jwtService;

    @Inject
    PermisosUsuarioService permisosUsuarioService;

    @Inject
    DatosUsuarioService datosUsuarioService;

    public record UsuarioAutenticado(Integer usuarioId, String nombre) {
    }

    /**
     * Comprueba las credenciales. Los fallos se registran en la misma transacción, por lo que
     * no se devuelve excepción: un resultado vacío significa credenciales no válidas.
     */
    @Transactional
    public Optional<UsuarioAutenticado> autenticar(String email, String password) {
        if (email == null || password == null) {
            return Optional.empty();
        }
        List<?> filas = em.createNativeQuery("""
                        SELECT id, nombre, contrasena_hash, activo, bloqueado, COALESCE(intentos_fallidos_login, 0),
                               bloqueado_hasta
                        FROM usuarios
                        WHERE email = :email
                        """)
                .setParameter("email", email.trim())
                .getResultList();
        if (filas.isEmpty()) {
            return Optional.empty();
        }
        Object[] fila = (Object[]) filas.get(0);
        Integer usuarioId = ((Number) fila[0]).intValue();
        String nombre = (String) fila[1];
        String hash = (String) fila[2];
        boolean activo = Boolean.TRUE.equals(fila[3]);
        boolean bloqueado = Boolean.TRUE.equals(fila[4]);
        int intentos = ((Number) fila[5]).intValue();
        LocalDateTime bloqueadoHasta = aFecha(fila[6]);
        LocalDateTime ahora = LocalDateTime.now();

        if (!activo || bloqueado || hash == null) {
            return Optional.empty();
        }
        if (bloqueadoHasta != null && bloqueadoHasta.isAfter(ahora)) {
            return Optional.empty();
        }
        if (!PasswordHasher.verificar(password, hash)) {
            // Al alcanzar el máximo se bloquea y el contador vuelve a 0 para la siguiente ventana
            int intentosNuevos = intentos + 1;
            boolean bloquear = intentosNuevos >= maxIntentosFallidos;
            em.createNativeQuery("""
                            UPDATE usuarios SET intentos_fallidos_login = :intentos, bloqueado_hasta = :hasta
                            WHERE id = :usuarioId
                            """)
                    .setParameter("intentos", bloquear ? 0 : intentosNuevos)
                    .setParameter("hasta", bloquear ? ahora.plusMinutes(minutosBloqueo) : bloqueadoHasta)
                    .setParameter("usuarioId", usuarioId)
                    .executeUpdate();
            return Optional.empty();
        }
        em.createNativeQuery("""
                        UPDATE usuarios SET intentos_fallidos_login = 0, bloqueado_hasta = NULL, ultimo_acceso = :ahora
                        WHERE id = :usuarioId
                        """)
                .setParameter("ahora", ahora)
                .setParameter("usuarioId", usuarioId)
                .executeUpdate();
        return Optional.of(new UsuarioAutenticado(usuarioId, nombre));
    }

    private static LocalDateTime aFecha(Object valor) {
        if (valor instanceof java.sql.Timestamp ts) {
            return ts.toLocalDateTime();
        }
        return (LocalDateTime) valor;
    }

    /**
     * Cambia la contraseña tras verificar la actual. Devuelve false si la actual no coincide.
     */
    @Transactional
    public boolean cambiarContrasena(Integer usuarioId, String passwordActual, String passwordNueva) {
        List<?> filas = em.createNativeQuery("SELECT contrasena_hash FROM usuarios WHERE id = :usuarioId AND activo = true")
                .setParameter("usuarioId", usuarioId)
                .getResultList();
        if (filas.isEmpty()) {
            return false;
        }
        String hash = (String) filas.get(0);
        if (!PasswordHasher.verificar(passwordActual, hash)) {
            return false;
        }
        em.createNativeQuery("""
                        UPDATE usuarios SET contrasena_hash = :hash, requiere_cambio_contraseña = false
                        WHERE id = :usuarioId
                        """)
                .setParameter("hash", PasswordHasher.hash(passwordNueva))
                .setParameter("usuarioId", usuarioId)
                .executeUpdate();
        return true;
    }

    /**
     * Abre la sesión del dispositivo: refresh token, JWT y registro de sesión activa.
     */
    @Transactional
    public LoginResponse abrirSesion(UsuarioAutenticado usuario, String dispositivoId,
                                     String userAgent, String ipAddress) {
        RefreshToken refreshToken = jwtService.generarRefreshToken(
                usuario.usuarioId(), dispositivoId, userAgent, ipAddress);
        var datos = datosUsuarioService.datosDe(usuario.usuarioId());
        Set<String> permisos = permisosUsuarioService.permisosDe(usuario.usuarioId());
        String jwt = jwtService.generarJwt(
                usuario.usuarioId(),
                datos.email(),
                datos.localId(),
                datos.esGod(),
                permisos,
                dispositivoId);
        jwtService.crearSesion(usuario.usuarioId(), dispositivoId, userAgent, ipAddress, jwt);
        return new LoginResponse(
                jwt,
                refreshToken.tokenEnClaro,
                usuario.usuarioId(),
                datos.email(),
                usuario.nombre(),
                datos.localId(),
                datos.esGod(),
                permisos);
    }
}
