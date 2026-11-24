package com.aljawas.backend.menus.service;

import com.aljawas.backend.menus.model.Menu;
import com.aljawas.backend.menus.dto.MenuResponseDto;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@ApplicationScoped
public class MenuService {
    
    @PersistenceContext
    private EntityManager em;
    
    @Transactional
    public Menu crearMenu(Integer localId, String nombre, BigDecimal precio, String descripcion, String imagenUrl) {
        Menu menu = new Menu(localId, nombre, precio);
        if (descripcion != null && !descripcion.trim().isEmpty()) {
            menu.setDescripcion(descripcion);
        }
        if (imagenUrl != null && !imagenUrl.trim().isEmpty()) {
            menu.setImagenUrl(imagenUrl);
        }
        em.persist(menu);
        return menu;
    }
    
    @Transactional
    public Menu actualizarMenu(Integer id, String nombre, BigDecimal precio, String descripcion, String imagenUrl, Boolean disponible) {
        Menu menu = em.find(Menu.class, id);
        if (menu == null) {
            return null;
        }
        
        if (nombre != null) {
            menu.setNombre(nombre);
        }
        if (precio != null) {
            menu.setPrecio(precio);
        }
        if (descripcion != null) {
            menu.setDescripcion(descripcion);
        }
        if (imagenUrl != null) {
            menu.setImagenUrl(imagenUrl);
        }
        if (disponible != null) {
            menu.setDisponible(disponible);
        }
        
        em.merge(menu);
        return menu;
    }
    
    @Transactional
    public boolean eliminarMenu(Integer id) {
        Menu menu = em.find(Menu.class, id);
        if (menu == null) {
            return false;
        }
        em.remove(menu);
        return true;
    }
    
    public Optional<Menu> obtenerPorId(Integer id) {
        try {
            Menu menu = em.find(Menu.class, id);
            return Optional.ofNullable(menu);
        } catch (Exception e) {
            return Optional.empty();
        }
    }
    
    public List<Menu> obtenerPorLocal(Integer localId) {
        try {
            return em.createQuery(
                "SELECT m FROM Menu m WHERE m.localId = :localId ORDER BY m.nombre",
                Menu.class
            ).setParameter("localId", localId)
            .getResultList();
        } catch (Exception e) {
            return List.of();
        }
    }
    
    public List<Menu> obtenerDisponiblesPorLocal(Integer localId) {
        try {
            return em.createQuery(
                "SELECT m FROM Menu m WHERE m.localId = :localId AND m.disponible = true ORDER BY m.nombre",
                Menu.class
            ).setParameter("localId", localId)
            .getResultList();
        } catch (Exception e) {
            return List.of();
        }
    }
    
    public List<Menu> obtenerTodos() {
        try {
            return em.createQuery(
                "SELECT m FROM Menu m WHERE m.disponible = true ORDER BY m.nombre",
                Menu.class
            ).getResultList();
        } catch (Exception e) {
            return List.of();
        }
    }
    
    public MenuResponseDto convertirADto(Menu menu) {
        if (menu == null) {
            return null;
        }
        return new MenuResponseDto(
            menu.getId(),
            menu.getLocalId(),
            menu.getNombre(),
            menu.getDescripcion(),
            menu.getPrecio(),
            menu.getDisponible(),
            menu.getImagenUrl(),
            menu.getFechaCreacion(),
            menu.getFechaActualizacion()
        );
    }
}
