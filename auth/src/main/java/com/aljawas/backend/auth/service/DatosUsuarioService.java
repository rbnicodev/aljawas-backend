package com.aljawas.backend.auth.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;

import java.util.List;

/**
 * Lee de la tabla usuarios los datos necesarios para emitir un JWT.
 */
@ApplicationScoped
public class DatosUsuarioService {

    @Inject
    EntityManager em;

    public record DatosUsuario(Integer usuarioId, String email, Integer localId,
                               boolean esGod, boolean activo, boolean bloqueado) {
    }

    /**
     * @return los datos del usuario, o null si no existe
     */
    public DatosUsuario datosDe(Integer usuarioId) {
        List<?> filas = em.createNativeQuery("""
                        SELECT email, local_id, es_god, activo, bloqueado
                        FROM usuarios
                        WHERE id = :usuarioId
                        """)
                .setParameter("usuarioId", usuarioId)
                .getResultList();
        if (filas.isEmpty()) {
            return null;
        }
        Object[] fila = (Object[]) filas.get(0);
        Integer localId = fila[1] == null ? null : ((Number) fila[1]).intValue();
        return new DatosUsuario(
                usuarioId,
                (String) fila[0],
                localId,
                Boolean.TRUE.equals(fila[2]),
                Boolean.TRUE.equals(fila[3]),
                Boolean.TRUE.equals(fila[4]));
    }
}
