package com.aljawas.backend.users.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record FacturaPagadaDto(Integer id, String concepto, String descripcion, BigDecimal importe,
                               BigDecimal cobrado, LocalDateTime fechaCreacion) {
}
