package com.aljawas.backend.news.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.hibernate.annotations.BatchSize;

@Entity
@Table(name = "noticias")
public class Noticia {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;
    
    @Column(name = "local_id", nullable = false)
    private Integer localId;
    
    @Column(name = "titulo", nullable = false)
    private String titulo;
    
    @Column(name = "subtitulo", length = 255)
    private String subtitulo;

    @Column(name = "contenido", nullable = false, columnDefinition = "TEXT")
    private String contenido;

    @Column(name = "pie", columnDefinition = "TEXT")
    private String pie;
    
    @Column(name = "autor_id", nullable = false)
    private Integer autorId;
    
    @Column(name = "imagen_url", length = 500)
    private String imagenUrl;
    
    /** Adjuntos (ámbito TABLON) en orden; el primero es la portada. */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "noticia_imagenes", joinColumns = @JoinColumn(name = "noticia_id"))
    @OrderColumn(name = "orden")
    @Column(name = "adjunto_id")
    @BatchSize(size = 50)
    private List<Integer> imagenes = new ArrayList<>();

    @Column(name = "publicada", nullable = false)
    private Boolean publicada = false;
    
    @Column(name = "fijada", nullable = false)
    private Boolean fijada = false;

    @Column(name = "fecha_publicacion")
    private LocalDateTime fechaPublicacion;
    
    @Column(name = "fecha_creacion", nullable = false, updatable = false)
    private LocalDateTime fechaCreacion;
    
    @Column(name = "fecha_actualizacion")
    private LocalDateTime fechaActualizacion;
    
    @PrePersist
    protected void onCreate() {
        fechaCreacion = LocalDateTime.now();
        fechaActualizacion = LocalDateTime.now();
    }
    
    @PreUpdate
    protected void onUpdate() {
        fechaActualizacion = LocalDateTime.now();
    }
    
    // Constructors
    public Noticia() {}
    
    public Noticia(Integer localId, String titulo, String contenido, Integer autorId) {
        this.localId = localId;
        this.titulo = titulo;
        this.contenido = contenido;
        this.autorId = autorId;
        this.publicada = false;
    }
    
    // Getters and Setters
    public Integer getId() {
        return id;
    }
    
    public void setId(Integer id) {
        this.id = id;
    }
    
    public Integer getLocalId() {
        return localId;
    }
    
    public void setLocalId(Integer localId) {
        this.localId = localId;
    }
    
    public String getTitulo() {
        return titulo;
    }
    
    public void setTitulo(String titulo) {
        this.titulo = titulo;
    }
    
    public String getSubtitulo() {
        return subtitulo;
    }

    public void setSubtitulo(String subtitulo) {
        this.subtitulo = subtitulo;
    }

    public String getPie() {
        return pie;
    }

    public void setPie(String pie) {
        this.pie = pie;
    }

    public String getContenido() {
        return contenido;
    }
    
    public void setContenido(String contenido) {
        this.contenido = contenido;
    }
    
    public Integer getAutorId() {
        return autorId;
    }
    
    public void setAutorId(Integer autorId) {
        this.autorId = autorId;
    }
    
    public String getImagenUrl() {
        return imagenUrl;
    }
    
    public void setImagenUrl(String imagenUrl) {
        this.imagenUrl = imagenUrl;
    }
    
    public Boolean getPublicada() {
        return publicada;
    }
    
    public void setPublicada(Boolean publicada) {
        this.publicada = publicada;
        if (publicada && this.fechaPublicacion == null) {
            this.fechaPublicacion = LocalDateTime.now();
        } else if (!publicada) {
            this.fechaPublicacion = null;
        }
    }
    
    public Boolean getFijada() {
        return fijada;
    }

    public void setFijada(Boolean fijada) {
        this.fijada = fijada;
    }

    public LocalDateTime getFechaPublicacion() {
        return fechaPublicacion;
    }
    
    public void setFechaPublicacion(LocalDateTime fechaPublicacion) {
        this.fechaPublicacion = fechaPublicacion;
    }
    
    public LocalDateTime getFechaCreacion() {
        return fechaCreacion;
    }
    
    public void setFechaCreacion(LocalDateTime fechaCreacion) {
        this.fechaCreacion = fechaCreacion;
    }
    
    public LocalDateTime getFechaActualizacion() {
        return fechaActualizacion;
    }
    
    public void setFechaActualizacion(LocalDateTime fechaActualizacion) {
        this.fechaActualizacion = fechaActualizacion;
    }
    
    @Override
    public String toString() {
        return "Noticia{" +
                "id=" + id +
                ", localId=" + localId +
                ", titulo='" + titulo + '\'' +
                ", publicada=" + publicada +
                '}';
    }

    public List<Integer> getImagenes() { return imagenes; }
    public void setImagenes(List<Integer> imagenes) {
        this.imagenes.clear();
        this.imagenes.addAll(imagenes);
    }
}
