package com.aljawas.backend.auth.service;

import com.aljawas.backend.shared.paginacion.Pagina;
import com.aljawas.backend.shared.paginacion.PeticionPagina;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/** Registro de los cambios hechos por el usuario god, en la tabla {@code auditoria}. */
@ApplicationScoped
public class AuditoriaGodService {

    @Inject
    EntityManager em;

    /**
     * @param accion  POST, PUT o DELETE
     * @param ruta    endpoint llamado, que dice qué se cambió (p. ej. /api/plataforma/ajustes/aljawas.avisos.hora)
     * @param antes   valor anterior, solo en ajustes y parámetros
     * @param despues valor nuevo, solo en ajustes y parámetros
     */
    public record CambioPlataforma(Integer id, LocalDateTime fecha, String accion, String ruta, Integer localId,
                         String localNombre, String antes, String despues) {
    }

    @Transactional
    public void registrar(Integer usuarioId, Integer localId, String accion, String ruta, String antes, String despues) {
        // clock_timestamp: CURRENT_TIMESTAMP es el del inicio de la transacción y la tabla no admite repetidos.
        // Las subconsultas evitan que un usuario o local ya borrado impida anotarlo.
        em.createNativeQuery("""
                INSERT INTO auditoria (local_id, usuario_id, entidad, accion, cambios_anteriores, cambios_nuevos, creado_en)
                VALUES ((SELECT id FROM locales WHERE id = CAST(:local AS INTEGER)),
                        (SELECT id FROM usuarios WHERE id = :usuario), 'plataforma', :accion,
                        jsonb_build_object('valor', CAST(:antes AS TEXT)),
                        jsonb_build_object('ruta', CAST(:ruta AS TEXT), 'valor', CAST(:despues AS TEXT)),
                        clock_timestamp())""")
            .setParameter("local", localId)
            .setParameter("usuario", usuarioId)
            .setParameter("accion", accion)
            .setParameter("ruta", ruta)
            .setParameter("antes", antes)
            .setParameter("despues", despues)
            .executeUpdate();
    }

    /** Del más reciente al más antiguo. */
    @SuppressWarnings("unchecked")
    public Pagina<CambioPlataforma> pagina(PeticionPagina peticion) {
        List<Object[]> filas = em.createNativeQuery("""
                SELECT a.id, a.creado_en, a.accion, a.cambios_nuevos ->> 'ruta', a.local_id, l.nombre,
                       a.cambios_anteriores ->> 'valor', a.cambios_nuevos ->> 'valor'
                FROM auditoria a LEFT JOIN locales l ON l.id = a.local_id
                WHERE a.entidad = 'plataforma' ORDER BY a.id DESC""")
            .setFirstResult(peticion.offset())
            .setMaxResults(peticion.pageSize())
            .getResultList();
        long total = ((Number) em.createNativeQuery("SELECT COUNT(*) FROM auditoria WHERE entidad = 'plataforma'")
            .getSingleResult()).longValue();
        return new Pagina<>(filas.stream().map(f -> new CambioPlataforma(((Number) f[0]).intValue(), fecha(f[1]), (String) f[2],
            (String) f[3], f[4] == null ? null : ((Number) f[4]).intValue(), (String) f[5], (String) f[6],
            (String) f[7])).toList(), total, peticion.page(), peticion.pageSize());
    }

    private static LocalDateTime fecha(Object valor) {
        return valor instanceof java.sql.Timestamp t ? t.toLocalDateTime() : (LocalDateTime) valor;
    }
}
