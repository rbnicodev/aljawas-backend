package com.aljawas.backend.users.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Roles y perfiles por defecto de un local. Los perfiles son fijos (no editables por el administrador):
 * cada uno agrupa roles, y los permisos de cada rol se copian de su rol global del sistema.
 * Es idempotente: no toca lo que ya exista en el local.
 */
@ApplicationScoped
public class PerfilesInicializador {

    /** Perfil por defecto: descripción y roles que incluye. */
    public record PerfilPorDefecto(String descripcion, List<String> roles) {
    }

    public static final Map<String, PerfilPorDefecto> PERFILES = perfiles();

    @Inject
    EntityManager em;

    /** Debe llamarse en la misma transacción que el alta del local. */
    public void inicializarLocal(Integer localId) {
        em.createNativeQuery("""
                INSERT INTO roles (local_id, nombre, descripcion, es_sistema, es_god, activo)
                SELECT :localId, g.nombre, g.descripcion, false, false, true
                FROM roles g
                WHERE g.local_id IS NULL AND g.es_sistema = true AND g.es_god = false
                  AND NOT EXISTS (SELECT 1 FROM roles r WHERE r.local_id = :localId AND r.nombre = g.nombre)
                """)
            .setParameter("localId", localId)
            .executeUpdate();
        em.createNativeQuery("""
                INSERT INTO roles_permisos (rol_id, permiso_id)
                SELECT rl.id, rp.permiso_id
                FROM roles rl
                JOIN roles g ON g.nombre = rl.nombre AND g.local_id IS NULL AND g.es_sistema = true AND g.es_god = false
                JOIN roles_permisos rp ON rp.rol_id = g.id
                WHERE rl.local_id = :localId
                  AND NOT EXISTS (SELECT 1 FROM roles_permisos x WHERE x.rol_id = rl.id AND x.permiso_id = rp.permiso_id)
                """)
            .setParameter("localId", localId)
            .executeUpdate();
        PERFILES.forEach((nombre, perfil) -> {
            em.createNativeQuery("""
                    INSERT INTO perfiles (local_id, nombre, descripcion, es_sistema, activo)
                    SELECT :localId, :nombre, :descripcion, true, true
                    WHERE NOT EXISTS (SELECT 1 FROM perfiles WHERE local_id = :localId AND nombre = :nombre)
                    """)
                .setParameter("localId", localId)
                .setParameter("nombre", nombre)
                .setParameter("descripcion", perfil.descripcion())
                .executeUpdate();
            em.createNativeQuery("""
                    INSERT INTO perfiles_roles (perfil_id, rol_id)
                    SELECT pf.id, r.id
                    FROM perfiles pf
                    JOIN roles r ON r.local_id = pf.local_id AND r.nombre IN (:roles)
                    WHERE pf.local_id = :localId AND pf.nombre = :nombre
                      AND NOT EXISTS (SELECT 1 FROM perfiles_roles x WHERE x.perfil_id = pf.id AND x.rol_id = r.id)
                    """)
                .setParameter("localId", localId)
                .setParameter("nombre", nombre)
                .setParameter("roles", perfil.roles())
                .executeUpdate();
        });
    }

    private static Map<String, PerfilPorDefecto> perfiles() {
        // Mismos perfiles que la migración V1 sembró en LOCAL_DEMO (y V28 en los locales sin perfiles)
        Map<String, PerfilPorDefecto> m = new LinkedHashMap<>();
        m.put("Usuario Estándar", new PerfilPorDefecto("Perfil básico para usuarios normales", List.of("usuario")));
        m.put("Tesorero", new PerfilPorDefecto("Perfil para gestionar pagos", List.of("usuario", "tesorero")));
        m.put("Redactor de Noticias", new PerfilPorDefecto("Perfil para redactar noticias", List.of("usuario", "noticias")));
        m.put("Cuartelero", new PerfilPorDefecto(
            "Gestiona los menús, precios, turnos y reservas de mesa del local", List.of("usuario", "cuartelero")));
        m.put("Administrador Local", new PerfilPorDefecto("Perfil de administrador del local", List.of("administrador")));
        return Collections.unmodifiableMap(m);
    }
}
