package com.aljawas.backend.payments.dto;

/** propia = creada por el local (editable); las comunes no se pueden editar. */
public record CategoriaResponse(Integer id, String codigo, String nombre, String tipo, Boolean activa, Boolean propia) {
}
