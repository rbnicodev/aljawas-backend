package com.aljawas.backend.parametros.dto;

/**
 * Valor con el que nace un parámetro en los locales nuevos.
 *
 * @param valorDeFabrica el que trae la aplicación
 * @param modificado     el god lo ha cambiado
 */
public record ParametroComunDto(String clave, String valor, String valorDeFabrica, Boolean modificado, String tipo,
                                String tooltip) {
}
