package com.aljawas.backend.inventario.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Producto del inventario del local. Sin precio solo se controlan las existencias. */
@Entity
@Table(name = "productos_inventario")
public class Producto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Integer id;

    @Column(name = "local_id", nullable = false)
    public Integer localId;

    @Column(nullable = false, length = 100)
    public String nombre;

    @Column(nullable = false, length = 30)
    public String unidad = "unidad";

    @Column(length = 50)
    public String grupo;

    @Column(precision = 10, scale = 2)
    public BigDecimal precio;

    @Column(nullable = false)
    public Integer stock = 0;

    @Column(name = "stock_minimo")
    public Integer stockMinimo;

    @Column(nullable = false)
    public Boolean activo = true;

    @Column(name = "fecha_creacion", nullable = false, insertable = false, updatable = false)
    public LocalDateTime fechaCreacion;
}
