package com.aljawas.backend.parametros.dto;

/**
 * @param aplicarATodos además de a los locales nuevos, pone el valor en todos los que ya existen (por defecto, no)
 */
public record GuardarParametroComunDto(String valor, Boolean aplicarATodos) {
}
