package com.aljawas.backend.reservations.dto;

import java.time.LocalDate;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotBlank;

public class CreateReservaDayDto {
    
    /** Opcional: por defecto, el usuario del token. Reservar para otro exige reservations.editar */
    private Integer usuarioId;
    
    /** Opcional: por defecto, el local del token (el god debe indicarlo) */
    private Integer localId;
    
    @NotNull(message = "fecha_reserva es obligatoria")
    private LocalDate fechaReserva;
    
    private String descripcion;
    
    // Constructor vacío
    public CreateReservaDayDto() {}
    
    // Constructor con parámetros
    public CreateReservaDayDto(Integer usuarioId, Integer localId, LocalDate fechaReserva) {
        this.usuarioId = usuarioId;
        this.localId = localId;
        this.fechaReserva = fechaReserva;
    }
    
    // Getters and Setters
    public Integer getUsuarioId() { return usuarioId; }
    public void setUsuarioId(Integer usuarioId) { this.usuarioId = usuarioId; }
    
    public Integer getLocalId() { return localId; }
    public void setLocalId(Integer localId) { this.localId = localId; }
    
    public LocalDate getFechaReserva() { return fechaReserva; }
    public void setFechaReserva(LocalDate fechaReserva) { this.fechaReserva = fechaReserva; }
    
    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) { this.descripcion = descripcion; }
}
