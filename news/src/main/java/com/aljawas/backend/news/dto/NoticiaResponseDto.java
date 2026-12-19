package com.aljawas.backend.news.dto;

import java.time.LocalDateTime;
import java.util.List;
import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public class NoticiaResponseDto {
    
    private Integer id;
    private Integer localId;
    private String titulo;
    private String subtitulo;
    private String contenido;
    private String pie;
    private Integer autorId;
    private String autorNombre;
    private Boolean fijada;
    private String imagenUrl;
    private List<Integer> imagenes;
    private Boolean publicada;
    private LocalDateTime fechaPublicacion;
    private LocalDateTime fechaCreacion;
    private LocalDateTime fechaActualizacion;
    
    // Constructor vacío
    public NoticiaResponseDto() {}
    
    // Constructor completo
    public NoticiaResponseDto(Integer id, Integer localId, String titulo, String subtitulo, String contenido,
                              String pie, Integer autorId, String imagenUrl, Boolean publicada,
                              LocalDateTime fechaPublicacion, LocalDateTime fechaCreacion,
                              LocalDateTime fechaActualizacion) {
        this.id = id;
        this.localId = localId;
        this.titulo = titulo;
        this.subtitulo = subtitulo;
        this.contenido = contenido;
        this.pie = pie;
        this.autorId = autorId;
        this.imagenUrl = imagenUrl;
        this.publicada = publicada;
        this.fechaPublicacion = fechaPublicacion;
        this.fechaCreacion = fechaCreacion;
        this.fechaActualizacion = fechaActualizacion;
    }
    
    // Getters and Setters
    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }
    
    public Integer getLocalId() { return localId; }
    public void setLocalId(Integer localId) { this.localId = localId; }
    
    public String getTitulo() { return titulo; }
    public void setTitulo(String titulo) { this.titulo = titulo; }
    
    public String getSubtitulo() { return subtitulo; }
    public void setSubtitulo(String subtitulo) { this.subtitulo = subtitulo; }

    public String getContenido() { return contenido; }
    public void setContenido(String contenido) { this.contenido = contenido; }

    public String getPie() { return pie; }
    public void setPie(String pie) { this.pie = pie; }
    
    public String getAutorNombre() { return autorNombre; }
    public void setAutorNombre(String autorNombre) { this.autorNombre = autorNombre; }

    public Boolean getFijada() { return fijada; }
    public void setFijada(Boolean fijada) { this.fijada = fijada; }

    public Integer getAutorId() { return autorId; }
    public void setAutorId(Integer autorId) { this.autorId = autorId; }
    
    public String getImagenUrl() { return imagenUrl; }
    public void setImagenUrl(String imagenUrl) { this.imagenUrl = imagenUrl; }
    
    /** Ids de adjuntos ({@code GET /api/adjuntos/{id}}); el primero es la portada. */
    public List<Integer> getImagenes() { return imagenes; }
    public void setImagenes(List<Integer> imagenes) { this.imagenes = imagenes; }

    public Boolean getPublicada() { return publicada; }
    public void setPublicada(Boolean publicada) { this.publicada = publicada; }
    
    public LocalDateTime getFechaPublicacion() { return fechaPublicacion; }
    public void setFechaPublicacion(LocalDateTime fechaPublicacion) { this.fechaPublicacion = fechaPublicacion; }
    
    public LocalDateTime getFechaCreacion() { return fechaCreacion; }
    public void setFechaCreacion(LocalDateTime fechaCreacion) { this.fechaCreacion = fechaCreacion; }
    
    public LocalDateTime getFechaActualizacion() { return fechaActualizacion; }
    public void setFechaActualizacion(LocalDateTime fechaActualizacion) { this.fechaActualizacion = fechaActualizacion; }
}
