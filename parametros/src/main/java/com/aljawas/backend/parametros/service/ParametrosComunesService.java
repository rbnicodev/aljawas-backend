package com.aljawas.backend.parametros.service;

import com.aljawas.backend.parametros.dto.ParametroComunDto;
import com.aljawas.backend.parametros.model.ParametrosPorDefecto;
import com.aljawas.backend.parametros.model.ValorPorDefecto;
import com.aljawas.backend.shared.ajustes.Ajustes;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.core.Response;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;

/** Valores comunes de los parámetros de local: con los que nace cada local nuevo. Los gestiona el god. */
@ApplicationScoped
public class ParametrosComunesService {

    @Inject
    EntityManager em;

    @Inject
    Ajustes ajustes;

    @Inject
    ParametrosService parametros;

    /** Los de fábrica con los cambios del god encima. */
    public Map<String, ValorPorDefecto> valores() {
        Map<String, String> cambiados = ajustes.guardados();
        Map<String, ValorPorDefecto> valores = new TreeMap<>();
        ParametrosPorDefecto.VALORES.forEach((clave, v) ->
            valores.put(clave, new ValorPorDefecto(cambiados.getOrDefault(clave, v.valor()), v.tipo())));
        return valores;
    }

    public List<ParametroComunDto> listar() {
        Map<String, String> cambiados = ajustes.guardados();
        Properties tooltips = ParametrosInicializador.cargarTooltips();
        return new TreeMap<>(ParametrosPorDefecto.VALORES).entrySet().stream()
            .map(e -> new ParametroComunDto(e.getKey(), cambiados.getOrDefault(e.getKey(), e.getValue().valor()),
                e.getValue().valor(), cambiados.containsKey(e.getKey()),
                e.getValue().tipo().name().toLowerCase(Locale.ROOT), tooltips.getProperty(e.getKey())))
            .toList();
    }

    public ParametroComunDto obtener(String clave) {
        return listar().stream().filter(p -> p.clave().equals(clave)).findFirst().orElseThrow(() ->
            new ParametroException(Response.Status.NOT_FOUND, "NO_ENCONTRADO", "Parámetro no encontrado: " + clave));
    }

    @Transactional
    public ParametroComunDto guardar(String clave, String valor, boolean aplicarATodos) {
        obtener(clave);
        if (valor == null) {
            throw new ParametroException(Response.Status.BAD_REQUEST, "CAMPO_REQUERIDO", "El campo valor es obligatorio");
        }
        // Cambiar la cuota de golpe generaría cargos a los socios: cada asociación fija la suya, desde el mes que quiera
        if (aplicarATodos && clave.startsWith("tesoreria.cuota")) {
            throw new ParametroException(Response.Status.CONFLICT, "PARAMETRO_DE_CADA_LOCAL",
                "La cuota la fija cada local: solo puedes cambiar el valor con el que nacen los nuevos");
        }
        String limpio = valor.trim();
        parametros.validarValor(ParametrosPorDefecto.VALORES.get(clave).tipo(), limpio);
        ajustes.guardar(clave, limpio);
        if (aplicarATodos) {
            em.createNativeQuery("UPDATE parametros SET valor = :valor, actualizado_en = CURRENT_TIMESTAMP "
                    + "WHERE clave = :clave AND valor <> :valor")
                .setParameter("valor", limpio)
                .setParameter("clave", clave)
                .executeUpdate();
        }
        return obtener(clave);
    }

    @Transactional
    public ParametroComunDto restaurar(String clave) {
        obtener(clave);
        ajustes.restaurar(clave);
        return obtener(clave);
    }
}
