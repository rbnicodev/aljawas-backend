package com.aljawas.backend.payments.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Obligación de pago. Sin usuario es una factura común del local (p. ej. mensualidades);
 * con usuario, es una obligación de ese usuario (p. ej. menús de mesa).
 * Lo cobrado se registra en {@link Pago} y el pendiente se calcula como importe - cobrado.
 */
@Entity
@Table(name = "facturas")
public class Factura {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "local_id", nullable = false)
    private Integer localId;

    @Column(name = "usuario_id")
    private Integer usuarioId;

    @Column(name = "concepto", nullable = false, length = 50)
    private String concepto;

    @Column(name = "descripcion", columnDefinition = "TEXT")
    private String descripcion;

    @Column(name = "importe", nullable = false, precision = 10, scale = 2)
    private BigDecimal importe;

    @Column(name = "historica", nullable = false)
    private boolean historica;

    @Column(name = "fecha_creacion", nullable = false, updatable = false)
    private LocalDateTime fechaCreacion;

    @Column(name = "fecha_actualizacion")
    private LocalDateTime fechaActualizacion;

    @PrePersist
    protected void onCreate() {
        fechaCreacion = LocalDateTime.now();
        fechaActualizacion = fechaCreacion;
    }

    @PreUpdate
    protected void onUpdate() {
        fechaActualizacion = LocalDateTime.now();
    }

    public Factura() {}

    public Factura(Integer localId, Integer usuarioId, String concepto, String descripcion, BigDecimal importe) {
        this.localId = localId;
        this.usuarioId = usuarioId;
        this.concepto = concepto;
        this.descripcion = descripcion;
        this.importe = importe;
    }

    public Integer getId() { return id; }

    public Integer getLocalId() { return localId; }

    public Integer getUsuarioId() { return usuarioId; }

    public String getConcepto() { return concepto; }

    public String getDescripcion() { return descripcion; }

    public BigDecimal getImporte() { return importe; }

    public void setImporte(BigDecimal importe) { this.importe = importe; }

    public boolean isHistorica() { return historica; }

    public LocalDateTime getFechaCreacion() { return fechaCreacion; }

    public LocalDateTime getFechaActualizacion() { return fechaActualizacion; }

    @Override
    public String toString() {
        return "Factura{id=" + id + ", localId=" + localId + ", usuarioId=" + usuarioId
            + ", concepto='" + concepto + "', importe=" + importe + '}';
    }
}
