package com.aljawas.backend.shared.paginacion;

import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Consulta JPQL paginada en la BBDD: ejecuta la página y el COUNT con el mismo filtro.
 * <pre>
 * ConsultaPaginada.de(em, Pago.class, "p", "FROM Pago p WHERE p.localId = :localId")
 *     .param("localId", localId)
 *     .ordenadaPor("p.fechaCreacion DESC, p.id DESC")
 *     .pagina(peticion);
 * </pre>
 */
public final class ConsultaPaginada<T> {

    private final EntityManager em;
    private final Class<T> tipo;
    private final String alias;
    private final String desde;
    private final Map<String, Object> params = new LinkedHashMap<>();
    private String orden = "";

    private ConsultaPaginada(EntityManager em, Class<T> tipo, String alias, String desde) {
        this.em = em;
        this.tipo = tipo;
        this.alias = alias;
        this.desde = desde;
    }

    /** {@code desde}: cláusulas FROM y WHERE, p. ej. {@code "FROM Pago p WHERE p.localId = :localId"}. */
    public static <T> ConsultaPaginada<T> de(EntityManager em, Class<T> tipo, String alias, String desde) {
        return new ConsultaPaginada<>(em, tipo, alias, desde);
    }

    public ConsultaPaginada<T> param(String nombre, Object valor) {
        params.put(nombre, valor);
        return this;
    }

    /** Orden obligatorio para que las páginas sean estables; incluir un desempate único (p. ej. el id). */
    public ConsultaPaginada<T> ordenadaPor(String orden) {
        this.orden = " ORDER BY " + orden;
        return this;
    }

    public Pagina<T> pagina(PeticionPagina peticion) {
        TypedQuery<T> consulta = em.createQuery("SELECT " + alias + " " + desde + orden, tipo)
            .setFirstResult(peticion.offset())
            .setMaxResults(peticion.pageSize());
        TypedQuery<Long> conteo = em.createQuery("SELECT COUNT(" + alias + ") " + desde, Long.class);
        params.forEach((k, v) -> {
            consulta.setParameter(k, v);
            conteo.setParameter(k, v);
        });
        List<T> items = consulta.getResultList();
        return new Pagina<>(items, conteo.getSingleResult(), peticion.page(), peticion.pageSize());
    }
}
