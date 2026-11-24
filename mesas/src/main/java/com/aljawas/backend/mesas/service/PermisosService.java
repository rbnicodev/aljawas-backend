package com.aljawas.backend.mesas.service;

import com.aljawas.backend.auth.filter.JwtSecurityContext.JwtPrincipal;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

@ApplicationScoped
public class PermisosService {

    @PersistenceContext
    private EntityManager em;

    /**
     * Comprueba el permiso a través de usuarios → perfiles_roles → roles_permisos → permisos. El usuario god los tiene todos.
     */
    public boolean tiene(JwtPrincipal principal, String codigo) {
        if (Boolean.TRUE.equals(principal.isGod())) {
            return true;
        }
        Number total = (Number) em.createNativeQuery(
                "SELECT COUNT(*) FROM usuarios u " +
                "JOIN perfiles_roles pr ON pr.perfil_id = u.perfil_id " +
                "JOIN roles_permisos rp ON rp.rol_id = pr.rol_id " +
                "JOIN permisos pe ON pe.id = rp.permiso_id " +
                "WHERE u.id = :usuarioId AND pe.codigo = :codigo")
            .setParameter("usuarioId", principal.getUserId())
            .setParameter("codigo", codigo)
            .getSingleResult();
        return total.longValue() > 0;
    }

    public void requerir(JwtPrincipal principal, String codigo) {
        if (!tiene(principal, codigo)) {
            throw new MesasException(jakarta.ws.rs.core.Response.Status.FORBIDDEN, "PERMISO_DENEGADO",
                "No tienes permiso para esta operación (" + codigo + ")");
        }
    }
}
