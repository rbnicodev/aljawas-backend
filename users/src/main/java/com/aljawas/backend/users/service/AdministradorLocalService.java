package com.aljawas.backend.users.service;

import com.aljawas.backend.users.dto.ActualizarUsuarioDto;
import com.aljawas.backend.users.dto.CrearUsuarioDto;
import com.aljawas.backend.users.model.Usuario;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.core.Response;

import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

/**
 * Primer administrador de un local, que nombra el usuario god (él no gestiona socios). Un administrador es quien
 * puede gestionar perfiles y roles: el permiso que nadie se puede quitar a sí mismo y con el que se dan los demás.
 */
@ApplicationScoped
public class AdministradorLocalService {

    public enum EstadoAdministrador {
        /** Nadie administra el local. */
        SIN_ADMINISTRADOR,
        /** Invitado, pero todavía no ha entrado: se puede reenviar la invitación o invitar a otra persona. */
        PENDIENTE,
        /** Hay al menos un administrador con acceso. Desde aquí los nombra el propio local. */
        ACTIVO
    }

    /** Usuarios de alta que administran un local y si ya tienen acceso (contraseña o cuenta vinculada). */
    private static final String ADMINISTRADORES = """
        SELECT DISTINCT u.id, u.local_id, u.email,
               (u.contrasena_hash IS NOT NULL OR EXISTS (SELECT 1 FROM oauth_tokens o WHERE o.usuario_id = u.id)) AS con_acceso,
               u.nombre
        FROM usuarios u
        JOIN perfiles_roles pr ON pr.perfil_id = u.perfil_id
        JOIN roles r ON r.id = pr.rol_id AND r.activo
        JOIN roles_permisos rp ON rp.rol_id = r.id
        JOIN permisos p ON p.id = rp.permiso_id AND p.codigo = 'admin.perfiles'
        WHERE u.local_id = :local AND u.activo AND NOT COALESCE(u.bloqueado, false)
        ORDER BY con_acceso DESC, u.nombre, u.id
        """;

    @Inject
    EntityManager em;

    @Inject
    UsuarioService usuarios;

    @SuppressWarnings("unchecked")
    private List<Object[]> administradores(Integer localId) {
        return em.createNativeQuery(ADMINISTRADORES).setParameter("local", localId).getResultList();
    }

    /** Lo justo para que el god pueda contactar con quien administra un local. No se amplía con más datos del socio. */
    public record Contacto(String nombre, String email, boolean conAcceso) {
    }

    public List<Contacto> contactos(Integer localId) {
        return administradores(localId).stream()
            .map(a -> new Contacto((String) a[4], (String) a[2], Boolean.TRUE.equals(a[3]))).toList();
    }

    public EstadoAdministrador estado(Integer localId) {
        List<Object[]> admins = administradores(localId);
        if (admins.isEmpty()) {
            return EstadoAdministrador.SIN_ADMINISTRADOR;
        }
        return admins.stream().anyMatch(a -> Boolean.TRUE.equals(a[3])) ? EstadoAdministrador.ACTIVO : EstadoAdministrador.PENDIENTE;
    }

    /**
     * Nombra administrador a quien tenga ese email: un socio de alta del local o, si no existe, uno nuevo. Solo
     * mientras nadie administre el local, para que el god no pueda darse acceso a los datos de uno en marcha.
     * Si había otro invitado que no llegó a entrar (p. ej. un email mal escrito), su invitación deja de valer.
     *
     * @return el administrador, para enviarle el enlace de acceso si aún no lo tiene
     */
    @Transactional
    public Usuario nombrar(Integer localId, String nombre, String email) {
        // Dos peticiones a la vez no pueden nombrar a dos
        List<?> local = em.createNativeQuery("SELECT activo FROM locales WHERE id = :id FOR UPDATE")
            .setParameter("id", localId).getResultList();
        if (local.isEmpty() || !Boolean.TRUE.equals(local.getFirst())) {
            throw new UsuarioException(Response.Status.BAD_REQUEST, "LOCAL_INVALIDO", "El local no existe o está inactivo");
        }
        if (estado(localId) == EstadoAdministrador.ACTIVO) {
            throw new UsuarioException(Response.Status.CONFLICT, "LOCAL_CON_ADMINISTRADOR",
                "El local ya tiene un administrador con acceso: los demás los nombra él");
        }
        Integer perfil = perfilAdministrador(localId);
        String buscado = email.trim().toLowerCase(Locale.ROOT);
        for (Object[] pendiente : administradores(localId)) {
            if (!buscado.equalsIgnoreCase((String) pendiente[2])) {
                usuarios.desactivar(((Number) pendiente[0]).intValue());
            }
        }
        List<Usuario> existentes = em.createQuery(
                "SELECT u FROM Usuario u WHERE lower(u.email) = :email AND u.localId = :local AND u.activo = true", Usuario.class)
            .setParameter("email", buscado).setParameter("local", localId).getResultList();
        if (existentes.isEmpty()) {
            return usuarios.crearPorAdmin(new CrearUsuarioDto(nombre, buscado, null, localId, perfil), localId);
        }
        return usuarios.actualizarPorAdmin(existentes.getFirst().getId(), new ActualizarUsuarioDto(null, null, null,
            perfil, null, null, null, null, null, null, null, null, null, null, null));
    }

    /**
     * Hace un cambio en un socio del local, salvo que con él se quede sin nadie que lo administre y ya haya entrado
     * (por baja, bloqueo o cambio de perfil): entonces se deshace.
     */
    @Transactional
    public <T> T conservandoAdministrador(Integer localId, Supplier<T> cambio) {
        // Dos a la vez no pueden quitarse el uno al otro
        em.createNativeQuery("SELECT id FROM locales WHERE id = :id FOR UPDATE").setParameter("id", localId).getResultList();
        boolean habia = estado(localId) == EstadoAdministrador.ACTIVO;
        T resultado = cambio.get();
        em.flush();
        if (habia && estado(localId) != EstadoAdministrador.ACTIVO) {
            throw new UsuarioException(Response.Status.CONFLICT, "ULTIMO_ADMINISTRADOR",
                "Es la única persona que administra el local: nombra antes a otra y espera a que entre");
        }
        return resultado;
    }

    private Integer perfilAdministrador(Integer localId) {
        List<?> perfiles = em.createNativeQuery("""
                SELECT pf.id FROM perfiles pf
                WHERE pf.local_id = :local AND pf.activo AND EXISTS (
                    SELECT 1 FROM perfiles_roles pr
                    JOIN roles r ON r.id = pr.rol_id AND r.activo
                    JOIN roles_permisos rp ON rp.rol_id = r.id
                    JOIN permisos p ON p.id = rp.permiso_id AND p.codigo = 'admin.perfiles'
                    WHERE pr.perfil_id = pf.id)
                ORDER BY pf.nombre <> 'Administrador Local', NOT COALESCE(pf.es_sistema, false), pf.id LIMIT 1""")
            .setParameter("local", localId).getResultList();
        if (perfiles.isEmpty()) {
            throw new UsuarioException(Response.Status.CONFLICT, "SIN_PERFIL_ADMINISTRADOR",
                "El local no tiene ningún perfil que gestione perfiles y roles");
        }
        return ((Number) perfiles.getFirst()).intValue();
    }
}
