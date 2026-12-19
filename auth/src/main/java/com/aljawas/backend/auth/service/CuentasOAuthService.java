package com.aljawas.backend.auth.service;

import com.aljawas.backend.auth.model.OAuthToken;
import com.aljawas.backend.auth.service.PasswordAuthService.UsuarioAutenticado;
import com.aljawas.backend.shared.error.ApiException;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.core.Response;
import org.jboss.logging.Logger;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Asocia la cuenta de un proveedor OAuth (Google, Facebook, Apple) con un usuario de Aljawas.
 * <p>
 * Los usuarios los da de alta un administrador por email; el login OAuth nunca crea usuarios.
 * La primera vez la cuenta se vincula con el usuario cuyo email coincide con el email <b>verificado</b> por el
 * proveedor; a partir de ahí se reconoce por el identificador del proveedor, aunque el email cambie.
 */
@ApplicationScoped
public class CuentasOAuthService {

    private static final Logger log = Logger.getLogger(CuentasOAuthService.class);

    /** Datos del usuario según el proveedor. */
    public record PerfilOAuth(String proveedor, String idProveedor, String email, boolean emailVerificado,
                              String nombre, String fotoUrl) {
    }

    /** Tokens devueltos por el proveedor (se guardan para futuras llamadas a su API). */
    public record TokensProveedor(String accessToken, String refreshToken, String idToken, String tokenType,
                                  Integer expiresIn, String scope) {
    }

    @Inject
    EntityManager em;

    @Inject
    DatosUsuarioService datosUsuarioService;

    /**
     * @return el usuario de Aljawas asociado a la cuenta del proveedor
     * @throws ApiException si no se puede asociar o el usuario no puede entrar
     */
    @Transactional
    public UsuarioAutenticado vincular(PerfilOAuth perfil, TokensProveedor tokens) {
        OAuthToken cuenta = OAuthToken.findByProveedorUsuarioId(perfil.proveedor(), perfil.idProveedor());
        if (cuenta == null) {
            Integer usuarioId = usuarioPorEmail(perfil);
            if (OAuthToken.count("usuarioId = ?1 AND proveedor = ?2", usuarioId, perfil.proveedor()) > 0) {
                log.warnf("El usuario %d ya tiene vinculada otra cuenta de %s", usuarioId, perfil.proveedor());
                throw new ApiException(Response.Status.CONFLICT, "CUENTA_YA_VINCULADA",
                    "Tu usuario ya está vinculado a otra cuenta de " + nombreProveedor(perfil.proveedor()));
            }
            verificarDisponible(usuarioId);
            cuenta = new OAuthToken();
            cuenta.usuarioId = usuarioId;
            cuenta.proveedor = perfil.proveedor();
            cuenta.proveedorUsuarioId = perfil.idProveedor();
            cuenta.creadoEn = LocalDateTime.now();
            log.infof("Cuenta de %s vinculada al usuario %d", perfil.proveedor(), usuarioId);
        } else {
            verificarDisponible(cuenta.usuarioId);
        }

        LocalDateTime ahora = LocalDateTime.now();
        cuenta.accessToken = tokens.accessToken();
        cuenta.refreshToken = tokens.refreshToken();
        cuenta.idToken = tokens.idToken();
        cuenta.tokenType = tokens.tokenType() != null ? tokens.tokenType() : "Bearer";
        cuenta.expiresIn = tokens.expiresIn();
        cuenta.expiraEn = tokens.expiresIn() != null ? ahora.plusSeconds(tokens.expiresIn()) : null;
        cuenta.scope = tokens.scope();
        cuenta.emailProveedor = perfil.email();
        cuenta.nombreProveedor = perfil.nombre();
        cuenta.fotoUrl = perfil.fotoUrl();
        cuenta.actualizadoEn = ahora;
        cuenta.persist();
        String nombre = (String) em.createNativeQuery("SELECT nombre FROM usuarios WHERE id = :id")
            .setParameter("id", cuenta.usuarioId)
            .getSingleResult();
        return new UsuarioAutenticado(cuenta.usuarioId, nombre);
    }

    private Integer usuarioPorEmail(PerfilOAuth perfil) {
        if (perfil.email() == null || perfil.email().isBlank() || !perfil.emailVerificado()) {
            throw new ApiException(Response.Status.UNAUTHORIZED, "EMAIL_NO_VERIFICADO",
                nombreProveedor(perfil.proveedor()) + " no ha confirmado tu email, así que no podemos asociarlo a tu usuario");
        }
        List<?> ids = em.createNativeQuery("SELECT id FROM usuarios WHERE lower(email) = lower(:email)")
            .setParameter("email", perfil.email().trim())
            .getResultList();
        if (ids.size() != 1) {
            if (ids.size() > 1) {
                log.errorf("Varios usuarios con el email del proveedor %s; no se vincula", perfil.proveedor());
            }
            throw new ApiException(Response.Status.UNAUTHORIZED, "USUARIO_NO_REGISTRADO",
                "No hay ningún usuario con el email " + perfil.email()
                    + ". Pide al administrador de tu local que te dé de alta");
        }
        return ((Number) ids.get(0)).intValue();
    }

    /** Usuario inactivo o bloqueado por un administrador. El bloqueo temporal por contraseñas fallidas no aplica. */
    private void verificarDisponible(Integer usuarioId) {
        DatosUsuarioService.DatosUsuario datos = datosUsuarioService.datosDe(usuarioId);
        if (datos == null || !datos.activo() || datos.bloqueado()) {
            throw new ApiException(Response.Status.UNAUTHORIZED, "USUARIO_NO_DISPONIBLE",
                "Tu usuario está desactivado o bloqueado. Contacta con el administrador de tu local");
        }
    }

    private static String nombreProveedor(String proveedor) {
        return switch (proveedor) {
            case "google" -> "Google";
            case "facebook" -> "Facebook";
            case "apple" -> "Apple";
            default -> proveedor;
        };
    }
}
