package com.aljawas.backend.app;

import com.aljawas.backend.parametros.model.TipoParametro;
import com.aljawas.backend.parametros.model.ValorPorDefecto;
import com.aljawas.backend.parametros.service.ParametrosService;
import io.quarkus.test.TestTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;

@QuarkusTest
class ParametrosServiceTest {

    @Inject
    ParametrosService parametros;

    @PersistenceContext
    EntityManager em;

    @Test
    @TestTransaction
    void inicializaParametroEnTodosLosLocalesConTooltipYTipo() {
        Integer localId = crearLocal("PARAM-INIT");
        Map<String, ValorPorDefecto> valores = Map.of(
            "test.aforo", new ValorPorDefecto("40", TipoParametro.INTEGER));

        parametros.inicializarTodosLosLocales(valores, tooltips("test.aforo", "Aforo por turno"));

        assertEquals(Optional.of(40), parametros.entero(localId, "test.aforo"));
        assertEquals("Aforo por turno", em.createNativeQuery(
                "SELECT tooltip FROM parametros WHERE local_id = :localId AND clave = 'test.aforo'")
            .setParameter("localId", localId)
            .getSingleResult());
        assertEquals("integer", em.createNativeQuery(
                "SELECT tipo FROM parametros WHERE local_id = :localId AND clave = 'test.aforo'")
            .setParameter("localId", localId)
            .getSingleResult());
    }

    @Test
    @TestTransaction
    void noSobrescribeValorYaConfiguradoEnElLocal() {
        Integer localId = crearLocal("PARAM-NO-SOBRESCRIBE");
        Map<String, ValorPorDefecto> valores = Map.of(
            "test.precio", new ValorPorDefecto("18.50", TipoParametro.DECIMAL));
        Properties tooltips = tooltips("test.precio", "Precio del menú");
        parametros.inicializarLocal(localId, valores, tooltips);

        em.createNativeQuery("UPDATE parametros SET valor = '20.00' WHERE local_id = :localId AND clave = 'test.precio'")
            .setParameter("localId", localId)
            .executeUpdate();
        parametros.inicializarLocal(localId, valores, tooltips);

        assertEquals(Optional.of(new BigDecimal("20.00")), parametros.decimal(localId, "test.precio"));
    }

    @Test
    @TestTransaction
    void alDarDeAltaUnLocalCreaSusParametrosYNoAfectaAOtros() {
        Integer otroLocalId = crearLocal("PARAM-OTRO");
        Map<String, ValorPorDefecto> valores = Map.of(
            "test.turnos", new ValorPorDefecto("3", TipoParametro.INTEGER));
        Properties tooltips = tooltips("test.turnos", "Turnos por día");

        Integer nuevoLocalId = crearLocal("PARAM-NUEVO");
        parametros.inicializarLocal(nuevoLocalId, valores, tooltips);

        assertEquals(Optional.of(3), parametros.entero(nuevoLocalId, "test.turnos"));
        assertEquals(Optional.empty(), parametros.entero(otroLocalId, "test.turnos"));
    }

    @Test
    @TestTransaction
    void devuelveVacioSiLaClaveNoExisteParaElLocal() {
        Integer localId = crearLocal("PARAM-VACIO");

        assertEquals(Optional.empty(), parametros.texto(localId, "clave.inexistente"));
        assertEquals(Optional.empty(), parametros.booleano(localId, "clave.inexistente"));
    }

    private Integer crearLocal(String codigo) {
        Object id = em.createNativeQuery(
                "INSERT INTO locales (codigo, nombre) VALUES (:codigo, :codigo) "
                + "ON CONFLICT (codigo) DO UPDATE SET nombre = locales.nombre RETURNING id")
            .setParameter("codigo", codigo)
            .getSingleResult();
        return ((Number) id).intValue();
    }

    private static Properties tooltips(String clave, String tooltip) {
        Properties properties = new Properties();
        properties.setProperty(clave, tooltip);
        return properties;
    }
}
