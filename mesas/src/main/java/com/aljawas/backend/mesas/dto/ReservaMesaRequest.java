package com.aljawas.backend.mesas.dto;

import java.util.List;

/**
 * @param usuarioId solo al crear y solo para gestores (mesas.gestionar): reservar en nombre de otro socio del
 *                  local. Sin él, la reserva es para uno mismo.
 */
public record ReservaMesaRequest(Integer ninos, List<ComensalMesaRequest> comensales, Integer usuarioId) {}
