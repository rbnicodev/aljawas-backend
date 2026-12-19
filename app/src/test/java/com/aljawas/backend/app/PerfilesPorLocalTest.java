package com.aljawas.backend.app;

import com.aljawas.backend.auth.service.PermisosUsuarioService;
import com.aljawas.backend.locales.dto.CreateLocalDto;
import com.aljawas.backend.locales.service.LocalService;
import com.aljawas.backend.users.dto.CrearUsuarioDto;
import com.aljawas.backend.users.dto.PerfilDto;
import com.aljawas.backend.users.model.Usuario;
import com.aljawas.backend.users.service.PerfilesInicializador;
import com.aljawas.backend.users.service.UsuarioService;
import io.quarkus.test.TestTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@QuarkusTest
class PerfilesPorLocalTest {

    @Inject
    LocalService locales;

    @Inject
    UsuarioService usuarios;

    @Inject
    PerfilesInicializador perfilesInicializador;

    @Inject
    PermisosUsuarioService permisos;

    @PersistenceContext
    EntityManager em;

    @Test
    @TestTransaction
    void unLocalNuevoTieneLosPerfilesPorDefectoConSusPermisos() {
        Integer localId = crearLocal();

        List<PerfilDto> perfiles = usuarios.listarPerfiles(localId);
        assertEquals(PerfilesInicializador.PERFILES.keySet(),
            Set.copyOf(perfiles.stream().map(PerfilDto::nombre).toList()));

        PerfilDto admin = porNombre(perfiles, "Administrador Local");
        assertTrue(admin.permisos().containsAll(List.of("admin.usuarios", "users.crear", "mesas.gestionar")));
        PerfilDto estandar = porNombre(perfiles, "Usuario Estándar");
        assertTrue(estandar.permisos().contains("news.listar"));
        assertFalse(estandar.permisos().contains("users.crear"));
        PerfilDto tesorero = porNombre(perfiles, "Tesorero");
        assertTrue(tesorero.permisos().containsAll(List.of("payments.procesar", "news.listar")));
    }

    @Test
    @TestTransaction
    void enUnLocalNuevoSePuedeDarDeAltaUnUsuarioQueRecibeLosPermisosDeSuPerfil() {
        Integer localId = crearLocal();
        Integer perfilAdmin = porNombre(usuarios.listarPerfiles(localId), "Administrador Local").id();

        Usuario admin = usuarios.crearPorAdmin(
            new CrearUsuarioDto("Admin " + System.nanoTime(), "admin-" + System.nanoTime() + "@example.com",
                null, localId, perfilAdmin), localId);
        em.flush();

        assertTrue(permisos.permisosDe(admin.getId()).contains("users.crear"));
    }

    @Test
    @TestTransaction
    void inicializarDosVecesNoDuplica() {
        Integer localId = crearLocal();
        perfilesInicializador.inicializarLocal(localId);

        assertEquals(PerfilesInicializador.PERFILES.size(), usuarios.listarPerfiles(localId).size());
        long roles = ((Number) em.createNativeQuery("SELECT COUNT(*) FROM roles WHERE local_id = :l")
            .setParameter("l", localId).getSingleResult()).longValue();
        assertEquals(5, roles);
    }

    private Integer crearLocal() {
        CreateLocalDto dto = new CreateLocalDto();
        dto.setCodigo("PERF-" + System.nanoTime());
        dto.setNombre("Local de prueba");
        return locales.crear(dto).getId();
    }

    private static PerfilDto porNombre(List<PerfilDto> perfiles, String nombre) {
        return perfiles.stream().filter(p -> p.nombre().equals(nombre)).findFirst().orElseThrow();
    }
}
