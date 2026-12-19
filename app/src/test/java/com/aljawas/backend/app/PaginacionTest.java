package com.aljawas.backend.app;

import com.aljawas.backend.news.model.Noticia;
import com.aljawas.backend.news.service.NoticiaService;
import com.aljawas.backend.shared.ApiResponse;
import com.aljawas.backend.shared.paginacion.Pagina;
import com.aljawas.backend.shared.paginacion.PeticionPagina;
import com.aljawas.backend.users.model.Usuario;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.quarkus.test.TestTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Paginación en BBDD con ConsultaPaginada (a través de las noticias publicadas de un local). */
@QuarkusTest
class PaginacionTest {

    @Inject
    NoticiaService noticias;

    @Inject
    ObjectMapper mapper;

    @PersistenceContext
    EntityManager em;

    @Test
    @TestTransaction
    void paginaEnBbddFiltrandoPorLocalYOrdenando() throws Exception {
        Integer local = crearLocal();
        Integer otroLocal = crearLocal();
        Integer autor = crearUsuario(local);
        LocalDateTime base = LocalDateTime.of(2026, 1, 1, 10, 0);
        for (int i = 1; i <= 25; i++) {
            crearNoticia(local, autor, "N" + i, true, base.plusDays(i));
        }
        crearNoticia(local, autor, "borrador", false, null);
        crearNoticia(otroLocal, crearUsuario(otroLocal), "de otro local", true, base);

        Pagina<Noticia> primera = noticias.paginaPublicadas(local, PeticionPagina.de(1, 10));
        assertEquals(25, primera.total());
        assertEquals(10, primera.items().size());
        assertEquals("N25", primera.items().get(0).getTitulo());
        assertTrue(primera.hasMore());

        Pagina<Noticia> ultima = noticias.paginaPublicadas(local, PeticionPagina.de(3, 10));
        assertEquals(5, ultima.items().size());
        assertEquals("N1", ultima.items().get(4).getTitulo());
        assertFalse(ultima.hasMore());

        JsonNode json = mapper.valueToTree(ApiResponse.paginada(primera.map(Noticia::getTitulo), "ok"));
        assertEquals(25, json.at("/pagination/total").asLong());
        assertEquals(10, json.at("/pagination/pageSize").asInt());
        assertTrue(json.at("/pagination/hasMore").asBoolean());
        assertEquals(10, json.get("data").size());
    }

    @Test
    void lasRespuestasNoPaginadasNoIncluyenPagination() {
        JsonNode json = mapper.valueToTree(ApiResponse.success("x", "ok"));
        assertFalse(json.has("pagination"));
    }

    private Integer crearLocal() {
        return ((Number) em.createNativeQuery("INSERT INTO locales (codigo, nombre) VALUES (:c, :c) RETURNING id")
            .setParameter("c", "PAG-" + System.nanoTime()).getSingleResult()).intValue();
    }

    private Integer crearUsuario(Integer localId) {
        Usuario u = new Usuario("Autor " + System.nanoTime(), "autor-" + System.nanoTime() + "@example.com", localId);
        em.persist(u);
        em.flush();
        return u.getId();
    }

    private void crearNoticia(Integer localId, Integer autor, String titulo, boolean publicada, LocalDateTime fecha) {
        Noticia n = new Noticia(localId, titulo, "contenido", autor);
        n.setPublicada(publicada);
        n.setFechaPublicacion(fecha);
        em.persist(n);
        em.flush();
    }
}
