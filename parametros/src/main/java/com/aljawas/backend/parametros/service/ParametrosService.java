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
    public void inicializar(Map<String, ValorPorDefecto> valores, Properties tooltips) {
        if (valores.isEmpty()) {
            return;
        }
        List<?> localIds = em.createNativeQuery("SELECT id FROM locales").getResultList();
        for (Map.Entry<String, ValorPorDefecto> entrada : valores.entrySet()) {
            String clave = entrada.getKey();
            ValorPorDefecto defecto = entrada.getValue();
            for (Object localId : localIds) {
                em.createNativeQuery(
                        "INSERT INTO parametros (local_id, clave, valor, tipo, tooltip) " +
                        "VALUES (:localId, :clave, :valor, :tipo, :tooltip) " +
                        "ON CONFLICT (local_id, clave) DO NOTHING")
                    .setParameter("localId", ((Number) localId).intValue())
                    .setParameter("clave", clave)
                    .setParameter("valor", defecto.valor())
                    .setParameter("tipo", defecto.tipo().name().toLowerCase(Locale.ROOT))
                    .setParameter("tooltip", tooltips.getProperty(clave))
                    .executeUpdate();
            }
        }
    }
}
