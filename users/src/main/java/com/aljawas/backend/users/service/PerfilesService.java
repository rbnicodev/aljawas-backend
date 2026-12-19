package com.aljawas.backend.users.service;

import com.aljawas.backend.users.dto.GuardarPerfilDto;
import com.aljawas.backend.users.dto.PerfilDto;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.core.Response;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * El administrador del local compone perfiles a partir de las funciones (roles) del local: socio, tesorería,
 * tablón, cuartelero y administración. Los perfiles por defecto se pueden editar pero no borrar.
 */
@ApplicationScoped
public class PerfilesService {

    /** Funciones que se pueden combinar en un perfil: nombre del rol del local. */
    public static final List<String> FUNCIONES = List.of("usuario", "tesorero", "noticias", "cuartelero", "administrador");

    private static final String ADMINISTRADOR = "administrador";

    @Inject
    EntityManager em;

    @Inject
    UsuarioService usuarios;

    @Transactional
    public PerfilDto crear(Integer localId, GuardarPerfilDto dto) {
        String nombre = nombre(dto.nombre());
        Set<String> funciones = funciones(dto.funciones());
        if (nombre == null) {
            throw new UsuarioException(Response.Status.BAD_REQUEST, "CAMPO_REQUERIDO", "El nombre del perfil es obligatorio");
        }
        validarNombreLibre(localId, nombre, null);
        Number id = (Number) em.createNativeQuery("""
                INSERT INTO perfiles (local_id, nombre, descripcion, es_sistema, activo)
                VALUES (:localId, :nombre, :descripcion, false, true) RETURNING id
                """)
            .setParameter("localId", localId)
            .setParameter("nombre", nombre)
            .setParameter("descripcion", texto(dto.descripcion()))
            .getSingleResult();
        fijarFunciones(id.intValue(), localId, funciones);
        return buscar(localId, id.intValue());
    }

    /**
     * Quien edita no puede quitarse a sí mismo la administración: se quedaría sin poder deshacerlo.
     */
    @Transactional
    public PerfilDto actualizar(Integer localId, Integer id, GuardarPerfilDto dto, Integer perfilDelSolicitante) {
        buscar(localId, id);
        String nombre = dto.nombre() == null ? null : nombre(dto.nombre());
        if (dto.nombre() != null && nombre == null) {
            throw new UsuarioException(Response.Status.BAD_REQUEST, "CAMPO_REQUERIDO", "El nombre del perfil es obligatorio");
        }
        if (nombre != null) {
            validarNombreLibre(localId, nombre, id);
            em.createNativeQuery("UPDATE perfiles SET nombre = :n, actualizado_en = now() WHERE id = :id")
                .setParameter("n", nombre).setParameter("id", id).executeUpdate();
        }
        if (dto.descripcion() != null) {
            em.createNativeQuery("UPDATE perfiles SET descripcion = :d, actualizado_en = now() WHERE id = :id")
                .setParameter("d", texto(dto.descripcion())).setParameter("id", id).executeUpdate();
        }
        if (dto.funciones() != null) {
            Set<String> funciones = funciones(dto.funciones());
            if (id.equals(perfilDelSolicitante) && !funciones.contains(ADMINISTRADOR)) {
                throw new UsuarioException(Response.Status.CONFLICT, "AUTO_BLOQUEO",
                    "No puedes quitar la administración a tu propio perfil");
            }
            fijarFunciones(id, localId, funciones);
        }
        return buscar(localId, id);
    }

    @Transactional
    public void eliminar(Integer localId, Integer id) {
        PerfilDto perfil = buscar(localId, id);
        if (Boolean.TRUE.equals(perfil.esSistema())) {
            throw new UsuarioException(Response.Status.CONFLICT, "PERFIL_DE_SISTEMA",
                "Los perfiles por defecto no se pueden borrar");
        }
        if (perfil.usuarios() > 0) {
            throw new UsuarioException(Response.Status.CONFLICT, "PERFIL_EN_USO",
                "Hay " + perfil.usuarios() + " socios con este perfil: cámbiales el perfil antes de borrarlo");
        }
        em.createNativeQuery("DELETE FROM perfiles WHERE id = :id").setParameter("id", id).executeUpdate();
    }

    public PerfilDto buscar(Integer localId, Integer id) {
        return usuarios.listarPerfiles(localId).stream().filter(p -> p.id().equals(id)).findFirst()
            .orElseThrow(() -> new UsuarioException(Response.Status.NOT_FOUND, "NO_ENCONTRADO", "Perfil no encontrado"));
    }

    private void fijarFunciones(Integer perfilId, Integer localId, Set<String> funciones) {
        em.createNativeQuery("DELETE FROM perfiles_roles WHERE perfil_id = :id").setParameter("id", perfilId).executeUpdate();
        int insertadas = em.createNativeQuery("""
                INSERT INTO perfiles_roles (perfil_id, rol_id)
                SELECT :perfilId, r.id FROM roles r
                WHERE r.local_id = :localId AND r.activo AND r.nombre IN (:funciones)
                """)
            .setParameter("perfilId", perfilId)
            .setParameter("localId", localId)
            .setParameter("funciones", funciones)
            .executeUpdate();
        if (insertadas != funciones.size()) {
            throw new UsuarioException(Response.Status.CONFLICT, "FUNCION_NO_DISPONIBLE",
                "Alguna función no está disponible en este local");
        }
    }

    private void validarNombreLibre(Integer localId, String nombre, Integer excluir) {
        Number n = (Number) em.createNativeQuery(
                "SELECT COUNT(*) FROM perfiles WHERE local_id = :l AND lower(nombre) = lower(:n) AND id <> :id")
            .setParameter("l", localId).setParameter("n", nombre).setParameter("id", excluir == null ? -1 : excluir)
            .getSingleResult();
        if (n.longValue() > 0) {
            throw new UsuarioException(Response.Status.CONFLICT, "PERFIL_DUPLICADO", "Ya hay un perfil con ese nombre");
        }
    }

    /** Siempre incluye "usuario" (lo básico de un socio) salvo en administración, que ya lo contiene. */
    private static Set<String> funciones(List<String> pedidas) {
        Set<String> f = new LinkedHashSet<>(pedidas == null ? List.of() : pedidas);
        if (f.isEmpty()) {
            throw new UsuarioException(Response.Status.BAD_REQUEST, "FUNCIONES_REQUERIDAS", "Elige al menos una función");
        }
        for (String x : f) {
            if (!FUNCIONES.contains(x)) {
                throw new UsuarioException(Response.Status.BAD_REQUEST, "FUNCION_INVALIDA", "Función desconocida: " + x);
            }
        }
        if (f.contains(ADMINISTRADOR)) {
            return Set.of(ADMINISTRADOR);
        }
        f.add("usuario");
        return f;
    }

    private static String nombre(String v) {
        String t = texto(v);
        if (t != null && t.length() > 100) {
            throw new UsuarioException(Response.Status.BAD_REQUEST, "NOMBRE_LARGO", "El nombre no puede superar 100 caracteres");
        }
        return t;
    }

    private static String texto(String v) {
        return v == null || v.isBlank() ? null : v.trim();
    }
}
