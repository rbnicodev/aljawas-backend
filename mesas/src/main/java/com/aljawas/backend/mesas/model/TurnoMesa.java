package com.aljawas.backend.mesas.model;

import jakarta.persistence.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Entity
@Table(name = "turnos_mesa")
public class TurnoMesa {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "local_id", nullable = false)
    private Integer localId;

    @Column(name = "programa_id", nullable = false)
    private Integer programaId;

    @Column(name = "plantilla_id")
    private Integer plantillaId;

    @Column(name = "nombre", nullable = false)
    private String nombre;

    @Column(name = "orden", nullable = false)
    private Integer orden;

    @Column(name = "fecha", nullable = false)
    private LocalDate fecha;

    @Column(name = "hora_inicio", nullable = false)
    private LocalTime horaInicio;

    @Column(name = "horas_limite_edicion")
    private Integer horasLimiteEdicion;

    /** Cuándo se notificó que se acababa el plazo; null = aún no. */
    @Column(name = "aviso_plazo_en")
    private LocalDateTime avisoPlazoEn;

    public LocalDateTime inicio() {
        return LocalDateTime.of(fecha, horaInicio);
    }

    public Integer getId() { return id; }
    public Integer getLocalId() { return localId; }
    public void setLocalId(Integer localId) { this.localId = localId; }
    public Integer getProgramaId() { return programaId; }
    public void setProgramaId(Integer programaId) { this.programaId = programaId; }
    public Integer getPlantillaId() { return plantillaId; }
    public void setPlantillaId(Integer plantillaId) { this.plantillaId = plantillaId; }
    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }
    public Integer getOrden() { return orden; }
    public void setOrden(Integer orden) { this.orden = orden; }
    public LocalDate getFecha() { return fecha; }
    public void setFecha(LocalDate fecha) { this.fecha = fecha; }
    public LocalTime getHoraInicio() { return horaInicio; }
    public void setHoraInicio(LocalTime horaInicio) { this.horaInicio = horaInicio; }

    public LocalDateTime getAvisoPlazoEn() { return avisoPlazoEn; }
    public void setAvisoPlazoEn(LocalDateTime avisoPlazoEn) { this.avisoPlazoEn = avisoPlazoEn; }
    public Integer getHorasLimiteEdicion() { return horasLimiteEdicion; }
    public void setHorasLimiteEdicion(Integer horasLimiteEdicion) { this.horasLimiteEdicion = horasLimiteEdicion; }
}
