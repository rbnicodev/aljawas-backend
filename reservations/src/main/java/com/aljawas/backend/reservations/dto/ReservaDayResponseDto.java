package com.aljawas.backend.reservations.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public class ReservaDayResponseDto {
    
    private Integer id;
    private Integer usuarioId;
    /** Nombre del socio que reserva */
    private String usuarioNombre;
    private Integer localId;
    private LocalDate fechaReserva;
    private String descripcion;
    private Boolean confirmada;
    private Boolean cancelada;
    private String motivoCancelacion;
    /** Rechazada por administración (el motivo, en motivoCancelacion) */
    private Boolean rechazada;
    private LocalDateTime fechaCreacion;
    private LocalDateTime fechaActualizacion;
    
    // Constructor vacío
    public ReservaDayResponseDto() {}
    
    // Constructor completo
    public ReservaDayResponseDto(Integer id, Integer usuarioId, Integer localId, 
                                  LocalDate fechaReserva, String descripcion, 
                                  Boolean confirmada, Boolean cancelada, 
                                  String motivoCancelacion, LocalDateTime fechaCreacion, 
                                  LocalDateTime fechaActualizacion) {
        this.id = id;
        this.usuarioId = usuarioId;
        this.localId = localId;
        this.fechaReserva = fechaReserva;
        this.descripcion = descripcion;
        this.confirmada = confirmada;
        this.cancelada = cancelada;
        this.motivoCancelacion = motivoCancelacion;
        this.fechaCreacion = fechaCreacion;
        this.fechaActualizacion = fechaActualizacion;
    }
    
    // Getters and Setters
    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }
    
    public Integer getUsuarioId() { return usuarioId; }
    public void setUsuarioId(Integer usuarioId) { this.usuarioId = usuarioId; }
    
    public String getUsuarioNombre() { return usuarioNombre; }
    public void setUsuarioNombre(String usuarioNombre) { this.usuarioNombre = usuarioNombre; }
    
    public Integer getLocalId() { return localId; }
    public void setLocalId(Integer localId) { this.localId = localId; }
    
    public LocalDate getFechaReserva() { return fechaReserva; }
    public void setFechaReserva(LocalDate fechaReserva) { this.fechaReserva = fechaReserva; }
    
    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) { this.descripcion = descripcion; }
    
    public Boolean getConfirmada() { return confirmada; }
    public void setConfirmada(Boolean confirmada) { this.confirmada = confirmada; }
    
    public Boolean getRechazada() { return rechazada; }
    public void setRechazada(Boolean rechazada) { this.rechazada = rechazada; }

    public Boolean getCancelada() { return cancelada; }
    public void setCancelada(Boolean cancelada) { this.cancelada = cancelada; }
    
    public String getMotivoCancelacion() { return motivoCancelacion; }
    public void setMotivoCancelacion(String motivoCancelacion) { this.motivoCancelacion = motivoCancelacion; }
    
    public LocalDateTime getFechaCreacion() { return fechaCreacion; }
    public void setFechaCreacion(LocalDateTime fechaCreacion) { this.fechaCreacion = fechaCreacion; }
    
    public LocalDateTime getFechaActualizacion() { return fechaActualizacion; }
    public void setFechaActualizacion(LocalDateTime fechaActualizacion) { this.fechaActualizacion = fechaActualizacion; }
}
