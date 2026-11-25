package com.aljawas.backend.mesas.dto;

import java.math.BigDecimal;
import java.util.List;

public record ReservaMesaResponse(
    Integer id,
    Integer localId,
    Integer turnoId,
    Integer usuarioId,
    Integer comensales,
    Integer ninos,
    BigDecimal precioTotal,
    Integer facturaId,
    List<ComensalMesaResponse> detalle
) {}
