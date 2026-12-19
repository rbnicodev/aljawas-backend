package com.aljawas.backend.parametros.service;

import com.aljawas.backend.parametros.dto.ActualizarParametroDto;
import com.aljawas.backend.parametros.dto.CrearParametroDto;
import com.aljawas.backend.parametros.dto.ParametroDto;
import com.aljawas.backend.parametros.model.TipoParametro;
import com.aljawas.backend.parametros.model.ValorPorDefecto;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.core.Response;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;

/**
 * Lectura y alta inicial de parámetros por local en la tabla {@code parametros}.
 */
@ApplicationScoped
public class ParametrosService {

    @PersistenceContext
    private EntityManager em;

    public Optional<String> texto(Integer localId, String clave) {
        List<?> filas = em.createNativeQuery(
                "SELECT valor FROM parametros WHERE local_id = :localId AND clave = :clave")
            .setParameter("localId", localId)
            .setParameter("clave", clave)
            .getResultList();
        return filas.isEmpty() ? Optional.empty() : Optional.of((String) filas.get(0));
    }

    public Optional<Integer> entero(Integer localId, String clave) {
        return texto(localId, clave).map(Integer::valueOf);
    }

    public Optional<Boolean> booleano(Integer localId, String clave) {
        return texto(localId, clave).map(Boolean::valueOf);
    }

    public Optional<BigDecimal> decimal(Integer localId, String clave) {
        return texto(localId, clave).map(BigDecimal::new);
    }

    @SuppressWarnings("unchecked")
    public List<ParametroDto> listar(Integer localId) {
        List<Object[]> filas = em.createNativeQuery(
                "SELECT clave, valor, tipo, tooltip FROM parametros WHERE local_id = :localId ORDER BY clave")
            .setParameter("localId", localId)
            .getResultList();
        return filas.stream().map(this::aDto).toList();
    }

    @SuppressWarnings("unchecked")
    public Optional<ParametroDto> obtener(Integer localId, String clave) {
        List<Object[]> filas = em.createNativeQuery(
                "SELECT clave, valor, tipo, tooltip FROM parametros WHERE local_id = :localId AND clave = :clave")
            .setParameter("localId", localId)
            .setParameter("clave", clave)
            .getResultList();
        return filas.isEmpty() ? Optional.empty() : Optional.of(aDto(filas.get(0)));
    }

    @Transactional
    public ParametroDto crear(Integer localId, CrearParametroDto dto) {
        String clave = requerido(dto.clave(), "clave");
        if (clave.length() > 100) {
            throw new ParametroException(Response.Status.BAD_REQUEST, "CLAVE_INVALIDA",
                "La clave no puede superar 100 caracteres");
        }
        if (obtener(localId, clave).isPresent()) {
            throw new ParametroException(Response.Status.CONFLICT, "CONFLICTO",
                "Ya existe el parámetro " + clave + " en este local");
        }
        TipoParametro tipo = dto.tipo() == null ? TipoParametro.STRING : tipoValido(dto.tipo());
        String valor = requerido(dto.valor(), "valor");
        validarValor(tipo, valor);
        em.createNativeQuery(
                "INSERT INTO parametros (local_id, clave, valor, tipo, tooltip) " +
                "VALUES (:localId, :clave, :valor, :tipo, :tooltip)")
            .setParameter("localId", localId)
            .setParameter("clave", clave)
            .setParameter("valor", valor)
            .setParameter("tipo", tipo.name().toLowerCase(Locale.ROOT))
            .setParameter("tooltip", dto.tooltip())
            .executeUpdate();
        return obtener(localId, clave).orElseThrow();
    }

    /** Edición parcial. Devuelve empty si el parámetro no existe en el local. */
    @Transactional
    public Optional<ParametroDto> actualizar(Integer localId, String clave, ActualizarParametroDto dto) {
        Optional<ParametroDto> actual = obtener(localId, clave);
        if (actual.isEmpty()) {
            return Optional.empty();
        }
        TipoParametro tipo = dto.tipo() == null
            ? tipoValido(actual.get().tipo())
            : tipoValido(dto.tipo());
        String valor = dto.valor() == null ? actual.get().valor() : dto.valor();
        validarValor(tipo, valor);
        String tooltip = dto.tooltip() == null ? actual.get().tooltip() : dto.tooltip();
        em.createNativeQuery(
                "UPDATE parametros SET valor = :valor, tipo = :tipo, tooltip = :tooltip, " +
                "actualizado_en = CURRENT_TIMESTAMP WHERE local_id = :localId AND clave = :clave")
            .setParameter("valor", valor)
            .setParameter("tipo", tipo.name().toLowerCase(Locale.ROOT))
            .setParameter("tooltip", tooltip)
            .setParameter("localId", localId)
            .setParameter("clave", clave)
            .executeUpdate();
        return obtener(localId, clave);
    }

    /** Borra el parámetro del local. Devuelve false si no existe. Los parámetros de sistema no se pueden borrar. */
    @Transactional
    public boolean eliminar(Integer localId, String clave) {
        List<?> sistema = em.createNativeQuery(
                "SELECT es_sistema FROM parametros WHERE local_id = :localId AND clave = :clave")
            .setParameter("localId", localId)
            .setParameter("clave", clave)
            .getResultList();
        if (sistema.isEmpty()) {
            return false;
        }
        if (Boolean.TRUE.equals(sistema.get(0))) {
            throw new ParametroException(Response.Status.CONFLICT, "PARAMETRO_SISTEMA",
                "El parámetro " + clave + " es de sistema y no se puede eliminar");
        }
        em.createNativeQuery("DELETE FROM parametros WHERE local_id = :localId AND clave = :clave")
            .setParameter("localId", localId)
            .setParameter("clave", clave)
            .executeUpdate();
        return true;
    }

    private ParametroDto aDto(Object[] fila) {
        return new ParametroDto((String) fila[0], (String) fila[1], (String) fila[2], (String) fila[3]);
    }

    private String requerido(String valor, String campo) {
        if (valor == null || valor.isBlank()) {
            throw new ParametroException(Response.Status.BAD_REQUEST, "CAMPO_REQUERIDO",
                "El campo " + campo + " es obligatorio");
        }
        return valor.trim();
    }

    private TipoParametro tipoValido(String tipo) {
        try {
            return TipoParametro.valueOf(tipo.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new ParametroException(Response.Status.BAD_REQUEST, "TIPO_INVALIDO",
                "Tipo no soportado: " + tipo + ". Valores: string, integer, boolean, decimal");
        }
    }

    private void validarValor(TipoParametro tipo, String valor) {
        try {
            switch (tipo) {
                case INTEGER -> Integer.parseInt(valor);
                case DECIMAL -> new BigDecimal(valor);
                case BOOLEAN -> {
                    if (!valor.equalsIgnoreCase("true") && !valor.equalsIgnoreCase("false")) {
                        throw new NumberFormatException(valor);
                    }
                }
                case STRING -> { }
            }
        } catch (NumberFormatException e) {
            throw new ParametroException(Response.Status.BAD_REQUEST, "VALOR_INVALIDO",
                "El valor '" + valor + "' no es válido para el tipo " + tipo.name().toLowerCase(Locale.ROOT));
        }
    }

    /**
     * Crea cada parámetro en todos los locales, salvo que ya exista esa fila.
     */
    @Transactional
    public void inicializarTodosLosLocales(Map<String, ValorPorDefecto> valores, Properties tooltips) {
        List<Integer> localIds = ((List<?>) em.createNativeQuery("SELECT id FROM locales").getResultList())
            .stream().map(id -> ((Number) id).intValue()).toList();
        insertarSiFalta(localIds, valores, tooltips);
    }

    /**
     * Crea cada parámetro en un local concreto. Debe ejecutarse en la misma transacción
     * que el alta del local.
     */
    @Transactional
    public void inicializarLocal(Integer localId, Map<String, ValorPorDefecto> valores, Properties tooltips) {
        insertarSiFalta(List.of(localId), valores, tooltips);
    }

    private void insertarSiFalta(List<Integer> localIds, Map<String, ValorPorDefecto> valores, Properties tooltips) {
        for (Map.Entry<String, ValorPorDefecto> entrada : valores.entrySet()) {
            String clave = entrada.getKey();
            ValorPorDefecto defecto = entrada.getValue();
            for (Integer localId : localIds) {
                em.createNativeQuery(
                        "INSERT INTO parametros (local_id, clave, valor, tipo, tooltip) " +
                        "VALUES (:localId, :clave, :valor, :tipo, :tooltip) " +
                        "ON CONFLICT (local_id, clave) DO NOTHING")
                    .setParameter("localId", localId)
                    .setParameter("clave", clave)
                    .setParameter("valor", defecto.valor())
                    .setParameter("tipo", defecto.tipo().name().toLowerCase(Locale.ROOT))
                    .setParameter("tooltip", tooltips.getProperty(clave))
                    .executeUpdate();
            }
        }
    }
}
