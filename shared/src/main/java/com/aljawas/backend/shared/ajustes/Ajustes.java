package com.aljawas.backend.shared.ajustes;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;
import org.eclipse.microprofile.config.ConfigProvider;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/** Lee y guarda los ajustes de la plataforma. Un cambio vale desde la siguiente lectura, sin reiniciar. */
@ApplicationScoped
public class Ajustes {

    @Inject
    EntityManager em;

    public String texto(Ajuste ajuste) {
        return guardado(ajuste.clave).orElseGet(() -> porDefecto(ajuste));
    }

    public int entero(Ajuste ajuste) {
        return Integer.parseInt(texto(ajuste).trim());
    }

    public boolean activo(Ajuste ajuste) {
        return Boolean.parseBoolean(texto(ajuste).trim());
    }

    /** El de application.properties (o su variable de entorno); si no está definido, el del catálogo. */
    public String porDefecto(Ajuste ajuste) {
        return ConfigProvider.getConfig().getOptionalValue(ajuste.clave, String.class).orElse(ajuste.porDefecto);
    }

    public Optional<String> guardado(String clave) {
        return em.createQuery("SELECT a.valor FROM AjustePlataforma a WHERE a.clave = :clave", String.class)
            .setParameter("clave", clave)
            .getResultStream().findFirst();
    }

    /** Todo lo cambiado respecto a los valores de fábrica, por clave. */
    public Map<String, String> guardados() {
        return em.createQuery("SELECT a FROM AjustePlataforma a", AjustePlataforma.class).getResultStream()
            .collect(Collectors.toMap(a -> a.clave, a -> a.valor));
    }

    /** Guarda el valor, que ya debe venir validado. */
    @Transactional
    public void guardar(String clave, String valor) {
        AjustePlataforma ajuste = em.find(AjustePlataforma.class, clave);
        if (ajuste == null) {
            ajuste = new AjustePlataforma();
            ajuste.clave = clave;
        }
        ajuste.valor = valor;
        ajuste.actualizadoEn = LocalDateTime.now();
        em.merge(ajuste);
    }

    /** Vuelve al valor de fábrica. */
    @Transactional
    public void restaurar(String clave) {
        em.createQuery("DELETE FROM AjustePlataforma a WHERE a.clave = :clave").setParameter("clave", clave).executeUpdate();
    }
}
