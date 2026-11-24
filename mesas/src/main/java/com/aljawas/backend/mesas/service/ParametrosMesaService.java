package com.aljawas.backend.mesas.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.core.Response;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Parámetros de mesas guardados por local en la tabla {@code parametros}.
 */
@ApplicationScoped
public class ParametrosMesaService {

    public static final String AFORO_ADULTOS = "mesas.aforo_adultos_por_turno";
    public static final String AFORO_NINOS = "mesas.aforo_ninos_por_turno";
    public static final String HORAS_LIMITE_EDICION = "mesas.horas_limite_edicion";
    public static final String HORAS_LIMITE_BORRADO = "mesas.horas_limite_borrado";

    private static final List<String> CLAVES = List.of(
        AFORO_ADULTOS, AFORO_NINOS, HORAS_LIMITE_EDICION, HORAS_LIMITE_BORRADO);

    @PersistenceContext
    private EntityManager em;

    public Map<String, String> obtener(Integer localId) {
        @SuppressWarnings("unchecked")
        List<Object[]> filas = em.createNativeQuery(
                "SELECT clave, valor FROM parametros WHERE local_id = :localId AND clave LIKE 'mesas.%' ORDER BY clave")
            .setParameter("localId", localId)
            .getResultList();
        Map<String, String> resultado = new LinkedHashMap<>();
        for (Object[] fila : filas) {
            resultado.put((String) fila[0], (String) fila[1]);
        }
        return resultado;
    }

    @Transactional
    public void actualizar(Integer localId, Map<String, String> valores) {
        if (valores == null || valores.isEmpty()) {
            throw new MesasException(Response.Status.BAD_REQUEST, "PARAMETROS_VACIOS", "Indica al menos un parámetro");
        }
        for (Map.Entry<String, String> entrada : valores.entrySet()) {
            String clave = entrada.getKey();
            if (!CLAVES.contains(clave)) {
                throw new MesasException(Response.Status.BAD_REQUEST, "PARAMETRO_DESCONOCIDO", "Parámetro desconocido: " + clave);
            }
            String valor = validar(clave, entrada.getValue());
            int actualizados = em.createNativeQuery(
                    "UPDATE parametros SET valor = :valor WHERE local_id = :localId AND clave = :clave")
                .setParameter("valor", valor)
                .setParameter("localId", localId)
                .setParameter("clave", clave)
                .executeUpdate();
            if (actualizados == 0) {
                throw new MesasException(Response.Status.NOT_FOUND, "PARAMETRO_NO_EXISTE",
                    "El local no tiene el parámetro " + clave);
            }
        }
    }

    public int entero(Integer localId, String clave) {
        return Integer.parseInt(texto(localId, clave));
    }

    public BigDecimal decimal(Integer localId, String clave) {
        return new BigDecimal(texto(localId, clave));
    }

    private String texto(Integer localId, String clave) {
        List<?> filas = em.createNativeQuery(
                "SELECT valor FROM parametros WHERE local_id = :localId AND clave = :clave")
            .setParameter("localId", localId)
            .setParameter("clave", clave)
            .getResultList();
        if (filas.isEmpty()) {
            throw new MesasException(Response.Status.CONFLICT, "PARAMETRO_NO_CONFIGURADO",
                "Falta el parámetro " + clave + " para este local");
        }
        return (String) filas.get(0);
    }

    private String validar(String clave, String valor) {
        if (valor == null || valor.isBlank()) {
            throw invalido(clave);
        }
        String limpio = valor.trim();
        try {
            if (Integer.parseInt(limpio) < 0) {
                throw invalido(clave);
            }
        } catch (NumberFormatException e) {
            throw invalido(clave);
        }
        return limpio;
    }

    private MesasException invalido(String clave) {
        return new MesasException(Response.Status.BAD_REQUEST, "PARAMETRO_INVALIDO", "Valor no válido para " + clave);
    }
}
