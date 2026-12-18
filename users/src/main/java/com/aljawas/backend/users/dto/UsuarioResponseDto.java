package com.aljawas.backend.users.dto;

import java.time.LocalDateTime;

public class UsuarioResponseDto {
    private Integer id;
    private String nombre;
    private String email;
    private String fotoUrl;
    private Integer localId;
    private Boolean esGod;
    private Boolean activo;
    private LocalDateTime fechaCreacion;
    private Integer perfilId;
    /** Bloqueo manual del administrador. */
    private Boolean bloqueado;
    /** Fin del bloqueo temporal por intentos fallidos; null si no está bloqueado. */
    private LocalDateTime bloqueadoHasta;
    
    // Constructors
    public UsuarioResponseDto() {}
    
    public UsuarioResponseDto(Integer id, String nombre, String email, String fotoUrl, 
                             Integer localId, Boolean esGod, Boolean activo, LocalDateTime fechaCreacion,
                             Integer perfilId) {
        this.id = id;
        this.nombre = nombre;
        this.email = email;
        this.fotoUrl = fotoUrl;
        this.localId = localId;
        this.esGod = esGod;
        this.activo = activo;
        this.fechaCreacion = fechaCreacion;
        this.perfilId = perfilId;
    }
    
    // Getters and Setters
    public Boolean getBloqueado() {
        return bloqueado;
    }

    public void setBloqueado(Boolean bloqueado) {
        this.bloqueado = bloqueado;
    }

    public LocalDateTime getBloqueadoHasta() {
        return bloqueadoHasta;
    }

    public void setBloqueadoHasta(LocalDateTime bloqueadoHasta) {
        this.bloqueadoHasta = bloqueadoHasta;
    }

    public Integer getId() {
        return id;
    }
    
    public void setId(Integer id) {
        this.id = id;
    }
    
    public String getNombre() {
        return nombre;
    }
    
    public void setNombre(String nombre) {
        this.nombre = nombre;
    }
    
    public String getEmail() {
        return email;
    }
    
    public void setEmail(String email) {
        this.email = email;
    }
    
    public String getFotoUrl() {
        return fotoUrl;
    }
    
    public void setFotoUrl(String fotoUrl) {
        this.fotoUrl = fotoUrl;
    }
    
    public Integer getLocalId() {
        return localId;
    }
    
    public void setLocalId(Integer localId) {
        this.localId = localId;
    }
    
    public Boolean getEsGod() {
        return esGod;
    }
    
    public void setEsGod(Boolean esGod) {
        this.esGod = esGod;
    }
    
    public Integer getPerfilId() {
        return perfilId;
    }

    public Boolean getActivo() {
        return activo;
    }
    
    public void setActivo(Boolean activo) {
        this.activo = activo;
    }
    
    public LocalDateTime getFechaCreacion() {
        return fechaCreacion;
    }
    
    public void setFechaCreacion(LocalDateTime fechaCreacion) {
        this.fechaCreacion = fechaCreacion;
    }
}
