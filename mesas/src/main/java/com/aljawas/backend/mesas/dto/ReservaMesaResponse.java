package com.aljawas.backend.mesas.dto;

import java.math.BigDecimal;
import java.util.List;

public record ReservaMesaResponse(
    Integer id,
    Integer localId,
    Integer turnoId,
    Integer usuarioId,
    /** Nombre del socio que reserva */
    String usuarioNombre,
    Integer comensales,
    Integer ninos,
    BigDecimal precioTotal,
    Integer facturaId,
    List<ComensalMesaResponse> detalle
) {}
