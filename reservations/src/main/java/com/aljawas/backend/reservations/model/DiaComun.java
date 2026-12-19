package com.aljawas.backend.reservations.model;

import jakarta.persistence.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** Día del local reservado para todos (fiestas, reuniones...): nadie puede reservarlo como propio. */
@Entity
@Table(name = "dias_comunes")
public class DiaComun {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Integer id;

    @Column(name = "local_id", nullable = false)
    public Integer localId;

    @Column(name = "fecha", nullable = false)
    public LocalDate fecha;

    @Column(name = "titulo", nullable = false, length = 120)
    public String titulo;

    @Column(name = "creado_por")
    public Integer creadoPor;

    @Column(name = "fecha_creacion", nullable = false, updatable = false)
    public LocalDateTime fechaCreacion;

    @PrePersist
    void alCrear() {
        fechaCreacion = LocalDateTime.now();
    }
}
