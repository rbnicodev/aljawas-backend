package com.aljawas.backend.reservations.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.time.LocalDate;

@Entity
@Table(name = "reservas_day")
public class ReservaDay {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;
    
    @Column(name = "usuario_id", nullable = false)
    private Integer usuarioId;
    
    @Column(name = "local_id", nullable = false)
    private Integer localId;
    
    @Column(name = "fecha_reserva", nullable = false)
    private LocalDate fechaReserva;
    
    @Column(name = "descripcion")
    private String descripcion;
    
    @Column(name = "confirmada", nullable = false)
    private Boolean confirmada = false;
    
    @Column(name = "cancelada", nullable = false)
    private Boolean cancelada = false;
    
    @Column(name = "motivo_cancelacion")
    private String motivoCancelacion;

    @Column(name = "rechazada", nullable = false)
    private Boolean rechazada = false;

    @Column(name = "decidida_por")
    private Integer decididaPor;

    @Column(name = "fecha_decision")
    private LocalDateTime fechaDecision;
    
    /** Cuándo se envió el email recordando dejar el local limpio (null: aún no). */
    @Column(name = "recordatorio_enviado_en")
    private LocalDateTime recordatorioEnviadoEn;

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
    public ReservaDay() {}
    
    public ReservaDay(Integer usuarioId, Integer localId, LocalDate fechaReserva) {
        this.usuarioId = usuarioId;
        this.localId = localId;
        this.fechaReserva = fechaReserva;
        this.confirmada = false;
        this.cancelada = false;
    }
    
    // Getters and Setters
    public Integer getId() {
        return id;
    }
    
    public void setId(Integer id) {
        this.id = id;
    }
    
    public Integer getUsuarioId() {
        return usuarioId;
    }
    
    public void setUsuarioId(Integer usuarioId) {
        this.usuarioId = usuarioId;
    }
    
    public Integer getLocalId() {
        return localId;
    }
    
    public void setLocalId(Integer localId) {
        this.localId = localId;
    }
    
    public LocalDate getFechaReserva() {
        return fechaReserva;
    }
    
    public void setFechaReserva(LocalDate fechaReserva) {
        this.fechaReserva = fechaReserva;
    }
    
    public String getDescripcion() {
        return descripcion;
    }
    
    public void setDescripcion(String descripcion) {
        this.descripcion = descripcion;
    }
    
    public Boolean getConfirmada() {
        return confirmada;
    }
    
    public void setConfirmada(Boolean confirmada) {
        this.confirmada = confirmada;
    }
    
    public Boolean getRechazada() { return rechazada; }
    public void setRechazada(Boolean rechazada) { this.rechazada = rechazada; }
    public Integer getDecididaPor() { return decididaPor; }
    public LocalDateTime getFechaDecision() { return fechaDecision; }

    /** Aprueba o rechaza: quién y cuándo. */
    public void decidir(Integer quien) {
        this.decididaPor = quien;
        this.fechaDecision = LocalDateTime.now();
    }

    public Boolean getCancelada() {
        return cancelada;
    }
    
    public void setCancelada(Boolean cancelada) {
        this.cancelada = cancelada;
    }
    
    public String getMotivoCancelacion() {
        return motivoCancelacion;
    }
    
    public void setMotivoCancelacion(String motivoCancelacion) {
        this.motivoCancelacion = motivoCancelacion;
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
        return "ReservaDay{" +
                "id=" + id +
                ", usuarioId=" + usuarioId +
                ", localId=" + localId +
                ", fechaReserva=" + fechaReserva +
                ", confirmada=" + confirmada +
                ", cancelada=" + cancelada +
                '}';
    }
}
