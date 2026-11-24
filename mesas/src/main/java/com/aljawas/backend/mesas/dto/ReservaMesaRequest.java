package com.aljawas.backend.mesas.dto;

import java.util.List;

public record ReservaMesaRequest(Integer ninos, List<ComensalMesaRequest> comensales) {}
