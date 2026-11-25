package com.aljawas.backend.payments.dto;

import com.aljawas.backend.payments.model.Factura;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Factura con su estado de cobro calculado (cobrado y pendiente se derivan de los pagos). */
public class FacturaResponseDto {

    private final Integer id;
    private final Integer localId;
    private final Integer usuarioId;
    private final boolean esComun;
    private final String concepto;
    private final String descripcion;
    private final BigDecimal importe;
    private final BigDecimal cobrado;
    private final BigDecimal pendiente;
    private final boolean pagada;
    private final boolean historica;
    private final LocalDateTime fechaCreacion;
    private final LocalDateTime fechaActualizacion;

    public FacturaResponseDto(Factura factura, BigDecimal cobrado) {
        this.id = factura.getId();
        this.localId = factura.getLocalId();
        this.usuarioId = factura.getUsuarioId();
        this.esComun = factura.getUsuarioId() == null;
        this.concepto = factura.getConcepto();
        this.descripcion = factura.getDescripcion();
        this.importe = factura.getImporte();
        this.cobrado = cobrado;
        this.pendiente = factura.getImporte().subtract(cobrado).max(BigDecimal.ZERO);
        this.pagada = pendiente.signum() == 0;
        this.historica = factura.isHistorica();
        this.fechaCreacion = factura.getFechaCreacion();
        this.fechaActualizacion = factura.getFechaActualizacion();
    }

    public Integer getId() { return id; }
    public Integer getLocalId() { return localId; }
    public Integer getUsuarioId() { return usuarioId; }
    public boolean isEsComun() { return esComun; }
    public String getConcepto() { return concepto; }
    public String getDescripcion() { return descripcion; }
    public BigDecimal getImporte() { return importe; }
    public BigDecimal getCobrado() { return cobrado; }
    public BigDecimal getPendiente() { return pendiente; }
    public boolean isPagada() { return pagada; }
    public boolean isHistorica() { return historica; }
    public LocalDateTime getFechaCreacion() { return fechaCreacion; }
    public LocalDateTime getFechaActualizacion() { return fechaActualizacion; }
}
