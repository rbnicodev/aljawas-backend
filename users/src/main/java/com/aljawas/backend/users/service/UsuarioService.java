package com.aljawas.backend.users.service;

import com.aljawas.backend.users.model.Usuario;
import com.aljawas.backend.users.dto.UsuarioResponseDto;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import java.util.List;
import java.util.Optional;

@ApplicationScoped
public class UsuarioService {
    
    @PersistenceContext
    private EntityManager em;
    
    @Transactional
    public Usuario crearUsuario(String nombre, String email, Integer localId, String fotoUrl) {
        // Verificar que el usuario no existe
        Optional<Usuario> existing = obtenerPorEmail(email);
        if (existing.isPresent()) {
            return existing.get();
        }
        
        Usuario usuario = new Usuario(nombre, email, localId);
        usuario.setFotoUrl(fotoUrl);
        
        em.persist(usuario);
        return usuario;
    }
    
    @Transactional
    public Usuario actualizarUsuario(Integer id, String nombre, String fotoUrl) {
        Usuario usuario = em.find(Usuario.class, id);
        if (usuario == null) {
            return null;
        }
        
        if (nombre != null) {
            usuario.setNombre(nombre);
        }
        if (fotoUrl != null) {
            usuario.setFotoUrl(fotoUrl);
        }
        
        em.merge(usuario);
        return usuario;
    }
    
    public Optional<Usuario> obtenerPorId(Integer id) {
        try {
            Usuario usuario = em.find(Usuario.class, id);
            return Optional.ofNullable(usuario);
        } catch (Exception e) {
            return Optional.empty();
        }
    }
    
    public Optional<Usuario> obtenerPorEmail(String email) {
        try {
            Usuario usuario = em.createQuery(
                "SELECT u FROM Usuario u WHERE u.email = :email",
                Usuario.class
            ).setParameter("email", email)
            .getSingleResult();
            return Optional.of(usuario);
        } catch (Exception e) {
            return Optional.empty();
        }
    }
    
    public List<Usuario> obtenerPorLocal(Integer localId) {
        try {
            return em.createQuery(
                "SELECT u FROM Usuario u WHERE u.localId = :localId AND u.activo = true ORDER BY u.nombre",
                Usuario.class
            ).setParameter("localId", localId)
            .getResultList();
        } catch (Exception e) {
            return List.of();
        }
    }
    
    public List<Usuario> obtenerTodos() {
        try {
            return em.createQuery(
                "SELECT u FROM Usuario u WHERE u.activo = true ORDER BY u.nombre",
                Usuario.class
            ).getResultList();
        } catch (Exception e) {
            return List.of();
        }
    }
    
    /**
     * Usuarios que el solicitante puede ver: god ve todos, quien gestiona usuarios ve los de su local,
     * el resto solo se ve a sí mismo.
     */
    public List<Usuario> obtenerVisiblesPara(Integer solicitanteId, Integer solicitanteLocalId,
                                             boolean esGod, boolean gestionaUsuarios) {
        if (esGod) {
            return obtenerTodos();
        }
        if (gestionaUsuarios) {
            return solicitanteLocalId == null ? List.of() : obtenerPorLocal(solicitanteLocalId);
        }
        return obtenerPorId(solicitanteId)
            .filter(Usuario::getActivo)
            .map(List::of)
            .orElse(List.of());
    }

    public boolean esVisiblePara(Usuario usuario, Integer solicitanteId, Integer solicitanteLocalId,
                                 boolean esGod, boolean gestionaUsuarios) {
        if (esGod) {
            return true;
        }
        if (gestionaUsuarios) {
            return solicitanteLocalId != null && solicitanteLocalId.equals(usuario.getLocalId());
        }
        return usuario.getId().equals(solicitanteId);
    }

    public UsuarioResponseDto convertirADto(Usuario usuario) {
        if (usuario == null) {
            return null;
        }
        return new UsuarioResponseDto(
            usuario.getId(),
            usuario.getNombre(),
            usuario.getEmail(),
            usuario.getFotoUrl(),
            usuario.getLocalId(),
            usuario.getEsGod(),
            usuario.getActivo(),
            usuario.getFechaCreacion()
        );
    }
}
