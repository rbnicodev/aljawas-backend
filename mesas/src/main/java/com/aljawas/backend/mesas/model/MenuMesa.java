package com.aljawas.backend.mesas.model;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;

/**
 * Menú de un turno (1:1). Agrupa los platos ofertados y el precio por menú de adulto y de niño.
 */
@Entity
@Table(name = "menus_mesa")
public class MenuMesa {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "local_id", nullable = false)
    private Integer localId;

    @Column(name = "turno_id", nullable = false, unique = true)
    private Integer turnoId;

    @JdbcTypeCode(SqlTypes.NUMERIC)
    @Column(name = "precio_adulto", nullable = false)
    private BigDecimal precioAdulto = BigDecimal.ZERO;

    @JdbcTypeCode(SqlTypes.NUMERIC)
    @Column(name = "precio_nino", nullable = false)
    private BigDecimal precioNino = BigDecimal.ZERO;

    public MenuMesa() {}

    public MenuMesa(Integer localId, Integer turnoId) {
        this.localId = localId;
        this.turnoId = turnoId;
    }

    public Integer getId() { return id; }
    public Integer getLocalId() { return localId; }
    public Integer getTurnoId() { return turnoId; }
    public BigDecimal getPrecioAdulto() { return precioAdulto; }
    public void setPrecioAdulto(BigDecimal precioAdulto) { this.precioAdulto = precioAdulto; }
    public BigDecimal getPrecioNino() { return precioNino; }
    public void setPrecioNino(BigDecimal precioNino) { this.precioNino = precioNino; }
}
