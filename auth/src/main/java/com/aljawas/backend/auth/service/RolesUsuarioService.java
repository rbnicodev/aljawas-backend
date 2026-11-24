package com.aljawas.backend.auth.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Resuelve los roles de un usuario (usuario → perfil → roles) para incluirlos en el JWT.
 */
@ApplicationScoped
public class RolesUsuarioService {

    @Inject
    EntityManager em;

    public Set<String> rolesDe(Integer usuarioId) {
        if (usuarioId == null) {
            return new HashSet<>();
        }
        List<?> nombres = em.createNativeQuery("""
                        SELECT r.nombre
                        FROM usuarios u
                        JOIN perfiles_roles pr ON pr.perfil_id = u.perfil_id
                        JOIN roles r ON r.id = pr.rol_id
                        WHERE u.id = :usuarioId AND r.activo = true
                        """)
                .setParameter("usuarioId", usuarioId)
                .getResultList();
        return nombres.stream().map(Object::toString).collect(Collectors.toCollection(HashSet::new));
    }
}
