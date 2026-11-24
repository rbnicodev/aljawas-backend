package com.aljawas.backend.menus.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;

public class CreateMenuDto {
    
    @NotNull(message = "local_id es obligatorio")
    private Integer localId;
    
    @NotBlank(message = "nombre es obligatorio")
    private String nombre;
    
    private String descripcion;
    
    @NotNull(message = "precio es obligatorio")
    @Positive(message = "precio debe ser mayor a 0")
    private BigDecimal precio;
    
    private String imagenUrl;
    
    // Constructor vacío
    public CreateMenuDto() {}
    
    // Constructor con parámetros
    public CreateMenuDto(Integer localId, String nombre, BigDecimal precio) {
        this.localId = localId;
        this.nombre = nombre;
        this.precio = precio;
    }
    
    // Getters and Setters
    public Integer getLocalId() { return localId; }
    public void setLocalId(Integer localId) { this.localId = localId; }
    
    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }
    
    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) { this.descripcion = descripcion; }
    
    public BigDecimal getPrecio() { return precio; }
    public void setPrecio(BigDecimal precio) { this.precio = precio; }
    
    public String getImagenUrl() { return imagenUrl; }
    public void setImagenUrl(String imagenUrl) { this.imagenUrl = imagenUrl; }
}
