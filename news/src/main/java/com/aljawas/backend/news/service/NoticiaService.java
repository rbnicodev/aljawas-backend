package com.aljawas.backend.news.service;

import com.aljawas.backend.news.model.Noticia;
import com.aljawas.backend.news.dto.NoticiaResponseDto;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@ApplicationScoped
public class NoticiaService {
    
    @PersistenceContext
    private EntityManager em;
    
    @Transactional
    public Noticia crearNoticia(Integer localId, String titulo, String subtitulo, String contenido, String pie,
                                Integer autorId, String imagenUrl) {
        Noticia noticia = new Noticia(localId, titulo, contenido, autorId);
        noticia.setSubtitulo(subtitulo);
        noticia.setPie(pie);
        if (imagenUrl != null && !imagenUrl.trim().isEmpty()) {
            noticia.setImagenUrl(imagenUrl);
        }
        em.persist(noticia);
        return noticia;
    }
    
    @Transactional
    public Noticia actualizarNoticia(Integer id, String titulo, String subtitulo, String contenido, String pie,
                                     String imagenUrl, Boolean publicada) {
        Noticia noticia = em.find(Noticia.class, id);
        if (noticia == null) {
            return null;
        }
        
        if (titulo != null) {
            noticia.setTitulo(titulo);
        }
        if (subtitulo != null) {
            noticia.setSubtitulo(subtitulo);
        }
        if (contenido != null) {
            noticia.setContenido(contenido);
        }
        if (pie != null) {
            noticia.setPie(pie);
        }
        if (imagenUrl != null) {
            noticia.setImagenUrl(imagenUrl);
        }
        if (publicada != null) {
            noticia.setPublicada(publicada);
        }
        
        em.merge(noticia);
        return noticia;
    }
    
    @Transactional
    public boolean eliminarNoticia(Integer id) {
        Noticia noticia = em.find(Noticia.class, id);
        if (noticia == null) {
            return false;
        }
        em.remove(noticia);
        return true;
    }
    
    public Optional<Noticia> obtenerPorId(Integer id) {
        try {
            Noticia noticia = em.find(Noticia.class, id);
            return Optional.ofNullable(noticia);
        } catch (Exception e) {
            return Optional.empty();
        }
    }
    
    public List<Noticia> obtenerPorLocal(Integer localId) {
        try {
            return em.createQuery(
                "SELECT n FROM Noticia n WHERE n.localId = :localId ORDER BY n.fechaPublicacion DESC, n.fechaCreacion DESC",
                Noticia.class
            ).setParameter("localId", localId)
            .getResultList();
        } catch (Exception e) {
            return List.of();
        }
    }
    
    public List<Noticia> obtenerPublicadasPorLocal(Integer localId) {
        try {
            return em.createQuery(
                "SELECT n FROM Noticia n WHERE n.localId = :localId AND n.publicada = true ORDER BY n.fechaPublicacion DESC",
                Noticia.class
            ).setParameter("localId", localId)
            .getResultList();
        } catch (Exception e) {
            return List.of();
        }
    }
    
    public List<Noticia> obtenerNoPublicadasPorLocal(Integer localId) {
        try {
            return em.createQuery(
                "SELECT n FROM Noticia n WHERE n.localId = :localId AND n.publicada = false ORDER BY n.fechaCreacion DESC",
                Noticia.class
            ).setParameter("localId", localId)
            .getResultList();
        } catch (Exception e) {
            return List.of();
        }
    }
    
    public List<Noticia> obtenerTodas() {
        try {
            return em.createQuery(
                "SELECT n FROM Noticia n ORDER BY n.fechaPublicacion DESC, n.fechaCreacion DESC",
                Noticia.class
            ).getResultList();
        } catch (Exception e) {
            return List.of();
        }
    }
    
    public NoticiaResponseDto convertirADto(Noticia noticia) {
        if (noticia == null) {
            return null;
        }
        return new NoticiaResponseDto(
            noticia.getId(),
            noticia.getLocalId(),
            noticia.getTitulo(),
            noticia.getSubtitulo(),
            noticia.getContenido(),
            noticia.getPie(),
            noticia.getAutorId(),
            noticia.getImagenUrl(),
            noticia.getPublicada(),
            noticia.getFechaPublicacion(),
            noticia.getFechaCreacion(),
            noticia.getFechaActualizacion()
        );
    }
}
