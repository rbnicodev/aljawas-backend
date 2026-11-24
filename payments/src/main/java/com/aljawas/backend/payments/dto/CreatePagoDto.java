package com.aljawas.backend.payments.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;

public class CreatePagoDto {
    
    @NotNull(message = "usuario_id es obligatorio")
    private Integer usuarioId;
    
    @NotNull(message = "local_id es obligatorio")
    private Integer localId;
    
    @NotNull(message = "monto es obligatorio")
    @Positive(message = "monto debe ser mayor a 0")
    private BigDecimal monto;
    
    private String descripcion;
    private String metodoPago;
    private String referencia;
    
    // Constructor vacío
    public CreatePagoDto() {}
    
    // Constructor con parámetros
    public CreatePagoDto(Integer usuarioId, Integer localId, BigDecimal monto) {
        this.usuarioId = usuarioId;
        this.localId = localId;
        this.monto = monto;
    }
    
    // Getters and Setters
    public Integer getUsuarioId() { return usuarioId; }
    public void setUsuarioId(Integer usuarioId) { this.usuarioId = usuarioId; }
    
    public Integer getLocalId() { return localId; }
    public void setLocalId(Integer localId) { this.localId = localId; }
    
    public BigDecimal getMonto() { return monto; }
    public void setMonto(BigDecimal monto) { this.monto = monto; }
    
    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) { this.descripcion = descripcion; }
    
    public String getMetodoPago() { return metodoPago; }
    public void setMetodoPago(String metodoPago) { this.metodoPago = metodoPago; }
    
    public String getReferencia() { return referencia; }
    public void setReferencia(String referencia) { this.referencia = referencia; }
}
