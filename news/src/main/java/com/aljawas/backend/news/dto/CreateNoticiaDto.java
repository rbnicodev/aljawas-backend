package com.aljawas.backend.news.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotBlank;

public class CreateNoticiaDto {
    
    @NotNull(message = "local_id es obligatorio")
    private Integer localId;
    
    @NotBlank(message = "titulo es obligatorio")
    private String titulo;
    
    @NotBlank(message = "contenido es obligatorio")
    private String contenido;
    
    @NotNull(message = "autor_id es obligatorio")
    private Integer autorId;
    
    private String imagenUrl;
    
    // Constructor vacío
    public CreateNoticiaDto() {}
    
    // Constructor con parámetros
    public CreateNoticiaDto(Integer localId, String titulo, String contenido, Integer autorId) {
        this.localId = localId;
        this.titulo = titulo;
        this.contenido = contenido;
        this.autorId = autorId;
    }
    
    // Getters and Setters
    public Integer getLocalId() { return localId; }
    public void setLocalId(Integer localId) { this.localId = localId; }
    
    public String getTitulo() { return titulo; }
    public void setTitulo(String titulo) { this.titulo = titulo; }
    
    public String getContenido() { return contenido; }
    public void setContenido(String contenido) { this.contenido = contenido; }
    
    public Integer getAutorId() { return autorId; }
    public void setAutorId(Integer autorId) { this.autorId = autorId; }
    
    public String getImagenUrl() { return imagenUrl; }
    public void setImagenUrl(String imagenUrl) { this.imagenUrl = imagenUrl; }
}
