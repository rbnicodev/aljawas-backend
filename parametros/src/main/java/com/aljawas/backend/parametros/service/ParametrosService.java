package com.aljawas.backend.parametros.service;

import com.aljawas.backend.parametros.model.ValorPorDefecto;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;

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
