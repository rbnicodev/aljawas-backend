package com.aljawas.backend.notificaciones.service;

import com.aljawas.backend.notificaciones.TipoNotificacion;
import com.aljawas.backend.notificaciones.dto.DispositivoPushDto;
import com.aljawas.backend.shared.error.ApiException;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.net.URI;
import java.security.GeneralSecurityException;
import java.util.Arrays;
import java.util.Base64;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** Dispositivos que han aceptado notificaciones. Cada uno es de un solo usuario: el último que lo registró. */
@ApplicationScoped
public class DispositivosPush {

    private static final int MAX_POR_USUARIO = 10;

    /** A dónde se manda y con qué claves se cifra. */
    record Destino(Integer id, String endpoint, String p256dh, String auth) {
    }

    @Inject
    EntityManager em;

    /** Servicios de los navegadores. El servidor llama a la dirección que da el cliente: solo se aceptan estas. */
    @ConfigProperty(name = "aljawas.push.servicios",
        defaultValue = "fcm.googleapis.com,.push.services.mozilla.com,.push.apple.com,.notify.windows.com")
    List<String> servicios;

    /** Alta o puesta al día del dispositivo. Devuelve los tipos que tiene silenciados. */
    @Transactional
    public Set<TipoNotificacion> registrar(Integer usuarioId, DispositivoPushDto d) {
        validar(d);
        String silenciados = d.silenciados() == null ? null
            : d.silenciados().stream().map(Enum::name).distinct().collect(Collectors.joining(","));
        // Si el móvil cambia de usuario, lo que silenció el anterior no se hereda
        String guardados = (String) em.createNativeQuery("""
                INSERT INTO push_dispositivos AS p (usuario_id, endpoint, p256dh, auth, silenciados)
                VALUES (:u, :e, :k, :a, COALESCE(CAST(:s AS VARCHAR), ''))
                ON CONFLICT (endpoint) DO UPDATE SET usuario_id = EXCLUDED.usuario_id, p256dh = EXCLUDED.p256dh,
                    auth = EXCLUDED.auth, visto_en = CURRENT_TIMESTAMP,
                    silenciados = COALESCE(CAST(:s AS VARCHAR),
                        CASE WHEN p.usuario_id = EXCLUDED.usuario_id THEN p.silenciados ELSE '' END)
                RETURNING silenciados""")
            .setParameter("u", usuarioId).setParameter("e", d.endpoint()).setParameter("k", d.p256dh())
            .setParameter("a", d.auth()).setParameter("s", silenciados).getSingleResult();
        em.createNativeQuery("""
                DELETE FROM push_dispositivos WHERE usuario_id = :u AND id NOT IN (
                    SELECT id FROM push_dispositivos WHERE usuario_id = :u ORDER BY visto_en DESC, id DESC LIMIT :max)""")
            .setParameter("u", usuarioId).setParameter("max", MAX_POR_USUARIO).executeUpdate();
        return guardados.isEmpty() ? EnumSet.noneOf(TipoNotificacion.class)
            : Arrays.stream(guardados.split(",")).map(TipoNotificacion::valueOf)
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(TipoNotificacion.class)));
    }

    @Transactional
    public void quitar(Integer usuarioId, String endpoint) {
        em.createNativeQuery("DELETE FROM push_dispositivos WHERE usuario_id = :u AND endpoint = :e")
            .setParameter("u", usuarioId).setParameter("e", endpoint).executeUpdate();
    }

    /** El navegador ya no lo quiere (app borrada, permiso retirado). */
    @Transactional
    void olvidar(Integer id) {
        em.createNativeQuery("DELETE FROM push_dispositivos WHERE id = :id").setParameter("id", id).executeUpdate();
    }

    private static final String ACTIVOS = "SELECT d.id, d.endpoint, d.p256dh, d.auth FROM push_dispositivos d "
        + "JOIN usuarios u ON u.id = d.usuario_id AND u.activo AND NOT COALESCE(u.bloqueado, false) "
        + "JOIN locales l ON l.id = u.local_id AND l.activo ";
    private static final String QUIERE = "NOT (:tipo = ANY (string_to_array(d.silenciados, ','))) ";

    @Transactional
    List<Destino> deUsuario(Integer usuarioId, TipoNotificacion tipo) {
        return destinos(em.createNativeQuery(ACTIVOS + "WHERE u.id = :u AND " + QUIERE)
            .setParameter("u", usuarioId).setParameter("tipo", tipo.name()));
    }

    /** Los de quien puede hacer algo con ese tipo de aviso en el local, según sus permisos de ahora. */
    @Transactional
    List<Destino> deLocal(Integer localId, TipoNotificacion tipo, Integer menosUsuario) {
        return destinos(em.createNativeQuery(ACTIVOS + "WHERE u.local_id = :l AND u.id <> :menos AND " + QUIERE + """
                AND EXISTS (SELECT 1 FROM perfiles_roles pr
                    JOIN roles r ON r.id = pr.rol_id AND r.activo
                    JOIN roles_permisos rp ON rp.rol_id = r.id
                    JOIN permisos p ON p.id = rp.permiso_id AND p.codigo = :permiso
                    WHERE pr.perfil_id = u.perfil_id)""")
            .setParameter("l", localId).setParameter("menos", menosUsuario == null ? -1 : menosUsuario)
            .setParameter("tipo", tipo.name()).setParameter("permiso", tipo.permiso));
    }

    /** Un dispositivo concreto del usuario, quiera los tipos que quiera (para la prueba). */
    @Transactional
    List<Destino> uno(Integer usuarioId, String endpoint) {
        return destinos(em.createNativeQuery(ACTIVOS + "WHERE u.id = :u AND d.endpoint = :e")
            .setParameter("u", usuarioId).setParameter("e", endpoint));
    }

    @SuppressWarnings("unchecked")
    private static List<Destino> destinos(jakarta.persistence.Query consulta) {
        return ((List<Object[]>) consulta.getResultList()).stream()
            .map(f -> new Destino(((Number) f[0]).intValue(), (String) f[1], (String) f[2], (String) f[3])).toList();
    }

    private void validar(DispositivoPushDto d) {
        if (d == null || d.endpoint() == null || d.p256dh() == null || d.auth() == null) {
            throw new ApiException(Response.Status.BAD_REQUEST, "CAMPO_REQUERIDO", "Faltan datos de la suscripción");
        }
        try {
            URI uri = URI.create(d.endpoint());
            if (d.endpoint().length() > 1000 || uri.getUserInfo() != null || !servicioConocido(uri)
                    || Base64.getUrlDecoder().decode(d.auth()).length != 16) {
                throw suscripcionInvalida();
            }
            CifradoPush.clavePublica(Base64.getUrlDecoder().decode(d.p256dh()));
        } catch (IllegalArgumentException | GeneralSecurityException e) {
            throw suscripcionInvalida();
        }
    }

    /** «.dominio» admite cualquier subdominio; «localhost:puerto» (solo si se configura, para los tests) admite http. */
    private boolean servicioConocido(URI uri) {
        String host = uri.getHost();
        if (host == null) {
            return false;
        }
        if (servicios.contains(uri.getAuthority()) && host.equals("localhost")) {
            return true;
        }
        return "https".equals(uri.getScheme()) && (uri.getPort() == -1 || uri.getPort() == 443)
            && servicios.stream().anyMatch(s -> s.startsWith(".") ? host.endsWith(s) : host.equals(s));
    }

    private static ApiException suscripcionInvalida() {
        return new ApiException(Response.Status.BAD_REQUEST, "SUSCRIPCION_INVALIDA",
            "Este navegador no ha dado una suscripción válida");
    }
}
