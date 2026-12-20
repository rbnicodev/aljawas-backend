package com.aljawas.backend.inventario.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Entrada del historial de existencias. CONSUMO y REPOSICION son de un socio; COMPRA y RECUENTO, de quien gestiona.
 * En un CONSUMO con precio, {@code pendiente} son las unidades sin reponer: las que se le cargan.
 */
@Entity
@Table(name = "movimientos_inventario")
public class MovimientoInventario {

    public enum Tipo { CONSUMO, REPOSICION, COMPRA, RECUENTO }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Integer id;

    @Column(name = "local_id", nullable = false)
    public Integer localId;

    @Column(name = "producto_id", nullable = false)
    public Integer productoId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    public Tipo tipo;

    @Column(nullable = false)
    public Integer cantidad;

    @Column(nullable = false)
    public Integer variacion;

    @Column(name = "stock_resultante", nullable = false)
    public Integer stockResultante;

    @Column(name = "usuario_id")
    public Integer usuarioId;

    @Column(name = "registrado_por")
    public Integer registradoPor;

    @Column(nullable = false)
    public LocalDateTime fecha;

    @Column(name = "precio_unitario", precision = 10, scale = 2)
    public BigDecimal precioUnitario;

    @Column(nullable = false)
    public Integer pendiente = 0;

    @Column(name = "movimiento_tesoreria_id")
    public Integer movimientoTesoreriaId;

    @Column(length = 255)
    public String nota;

    @Column(nullable = false)
    public Boolean anulado = false;

    @Column(name = "anulado_por")
    public Integer anuladoPor;

    @Column(name = "fecha_anulacion")
    public LocalDateTime fechaAnulacion;
}
