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

    /**
     * @param activo      el usuario está de alta y su local, activo
     * @param nombre      nombre del socio, el mismo que muestra la gestión de usuarios
     * @param localNombre nombre del local, o null si el usuario no tiene
     */
    public record DatosUsuario(Integer usuarioId, String email, Integer localId,
                               boolean esGod, boolean activo, boolean bloqueado,
                               String nombre, String localNombre) {
    }

    /**
     * @return los datos del usuario, o null si no existe
     */
    public DatosUsuario datosDe(Integer usuarioId) {
        List<?> filas = em.createNativeQuery("""
                        SELECT u.email, u.local_id, u.es_god, u.activo AND COALESCE(l.activo, true), u.bloqueado,
                               u.nombre, l.nombre
                        FROM usuarios u
                        LEFT JOIN locales l ON l.id = u.local_id
                        WHERE u.id = :usuarioId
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
                Boolean.TRUE.equals(fila[4]),
                (String) fila[5],
                (String) fila[6]);
    }
}
