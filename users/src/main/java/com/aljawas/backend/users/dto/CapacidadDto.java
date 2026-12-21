package com.aljawas.backend.users.dto;

import java.util.List;

/**
 * Lo que se puede marcar en un rol, explicado para la junta. Cada capacidad agrupa los permisos técnicos que necesita.
 *
 * @param seccion parte de la app (Reservas, Mesas, Tablón...), para agruparlas en pantalla
 */
public record CapacidadDto(String clave, String seccion, String nombre, String detalle, List<String> permisos) {
}
