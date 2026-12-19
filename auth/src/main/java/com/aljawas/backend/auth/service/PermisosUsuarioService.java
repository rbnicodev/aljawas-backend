package com.aljawas.backend.auth.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Resuelve los permisos efectivos de un usuario (usuario → perfil → roles → permisos) para incluirlos en el JWT.
 */
@ApplicationScoped
public class PermisosUsuarioService {

    @Inject
    EntityManager em;

    public Set<String> permisosDe(Integer usuarioId) {
        if (usuarioId == null) {
            return new HashSet<>();
        }
        List<?> codigos = em.createNativeQuery("""
                        SELECT DISTINCT p.codigo
                        FROM usuarios u
                        JOIN perfiles_roles pr ON pr.perfil_id = u.perfil_id
                        JOIN roles r ON r.id = pr.rol_id AND r.activo = true
                        JOIN roles_permisos rp ON rp.rol_id = r.id
                        JOIN permisos p ON p.id = rp.permiso_id
                        WHERE u.id = :usuarioId
                        """)
                .setParameter("usuarioId", usuarioId)
                .getResultList();
        return codigos.stream().map(Object::toString).collect(Collectors.toCollection(HashSet::new));
    }
}
