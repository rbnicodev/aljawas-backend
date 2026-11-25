package com.aljawas.backend.payments.dto;

import com.aljawas.backend.payments.model.Pago;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PagoResponseDto(
    Integer id,
    Integer usuarioId,
    Integer localId,
    BigDecimal monto,
    Integer facturaId,
    String descripcion,
    String metodoPago,
    String referencia,
    LocalDateTime fechaCreacion
) {
    public static PagoResponseDto from(Pago pago) {
        return new PagoResponseDto(pago.getId(), pago.getUsuarioId(), pago.getLocalId(), pago.getMonto(),
            pago.getFacturaId(), pago.getDescripcion(), pago.getMetodoPago(), pago.getReferencia(),
            pago.getFechaCreacion());
    }
}
