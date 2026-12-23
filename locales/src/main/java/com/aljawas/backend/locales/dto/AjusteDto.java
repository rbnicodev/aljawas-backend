package com.aljawas.backend.locales.dto;

import com.aljawas.backend.shared.ajustes.Ajuste;

/**
 * Ajuste de toda la plataforma.
 *
 * @param valorDeFabrica el que vale si no se cambia
 * @param tipo           integer, boolean o string
 * @param minimo         solo en los integer
 * @param maximo         valor máximo en los integer; longitud máxima en los string
 * @param modificado     tiene un valor guardado distinto del de fábrica
 */
public record AjusteDto(String clave, String seccion, String descripcion, String tipo, String valor,
                        String valorDeFabrica, Integer minimo, Integer maximo, Boolean modificado) {

    public static AjusteDto de(Ajuste a, String guardado, String porDefecto) {
        return new AjusteDto(a.clave, a.seccion, a.descripcion, a.tipo.name().toLowerCase(java.util.Locale.ROOT),
            guardado == null ? porDefecto : guardado, porDefecto, a.minimo, a.maximo, guardado != null);
    }
}
