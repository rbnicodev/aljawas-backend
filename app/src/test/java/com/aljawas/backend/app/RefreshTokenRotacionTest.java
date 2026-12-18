package com.aljawas.backend.app;

import com.aljawas.backend.auth.model.RefreshToken;
import com.aljawas.backend.auth.service.JwtService;
import com.aljawas.backend.shared.security.TokensOpacos;
import com.aljawas.backend.users.model.Usuario;
import io.quarkus.test.TestTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@QuarkusTest
class RefreshTokenRotacionTest {

    private static final String DISPOSITIVO = "dispositivo-rotacion";

    @Inject
    JwtService jwtService;

    @PersistenceContext
    EntityManager em;

    @Test
    @TestTransaction
    void enBbddSoloSeGuardaElHashDelToken() {
        Integer usuarioId = crearUsuario();
        RefreshToken emitido = jwtService.generarRefreshToken(usuarioId, DISPOSITIVO, "ua", "127.0.0.1");

        String guardado = (String) em.createNativeQuery("SELECT token FROM refresh_tokens WHERE id = :id")
            .setParameter("id", emitido.id).getSingleResult();
        assertNotEquals(emitido.tokenEnClaro, guardado);
        assertEquals(TokensOpacos.hash(emitido.tokenEnClaro), guardado);
    }

    @Test
    @TestTransaction
    void cadaRefrescoDevuelveUnTokenNuevoYElAnteriorDejaDeValer() {
        Integer usuarioId = crearUsuario();
        String inicial = jwtService.generarRefreshToken(usuarioId, DISPOSITIVO, "ua", "127.0.0.1").tokenEnClaro;

        JwtService.Refresco refresco = jwtService.refrescarJwt(inicial, DISPOSITIVO);
        assertNotNull(refresco.accessToken());
        assertNotEquals(inicial, refresco.refreshToken());

        // Dentro del margen de gracia el token viejo se rechaza pero la sesión sigue viva
        SecurityException e = assertThrows(SecurityException.class, () -> jwtService.refrescarJwt(inicial, DISPOSITIVO));
        assertTrue(e.getMessage().contains("ya usado"));
        assertNotNull(jwtService.refrescarJwt(refresco.refreshToken(), DISPOSITIVO).refreshToken());
    }

    @Test
    @TestTransaction
    void reutilizarUnTokenRotadoFueraDelMargenCierraLaSesionDelDispositivo() {
        Integer usuarioId = crearUsuario();
        String inicial = jwtService.generarRefreshToken(usuarioId, DISPOSITIVO, "ua", "127.0.0.1").tokenEnClaro;
        String actual = jwtService.refrescarJwt(inicial, DISPOSITIVO).refreshToken();
        em.createNativeQuery("UPDATE refresh_tokens SET rotado_en = now() - INTERVAL '5 minutes' WHERE usuario_id = :id")
            .setParameter("id", usuarioId).executeUpdate();
        em.clear();

        SecurityException e = assertThrows(SecurityException.class, () -> jwtService.refrescarJwt(inicial, DISPOSITIVO));
        assertTrue(e.getMessage().contains("reutilizado"));

        // El token legítimo más reciente también queda revocado
        assertThrows(SecurityException.class, () -> jwtService.refrescarJwt(actual, DISPOSITIVO));
        assertFalse((Boolean) em.createNativeQuery("SELECT est_activo FROM refresh_tokens WHERE usuario_id = :id")
            .setParameter("id", usuarioId).getSingleResult());
    }

    @Test
    @TestTransaction
    void unTokenDesconocidoSeRechaza() {
        assertThrows(SecurityException.class, () -> jwtService.refrescarJwt("no-existe", DISPOSITIVO));
    }

    private Integer crearUsuario() {
        Integer localId = ((Number) em.createNativeQuery(
                "INSERT INTO locales (codigo, nombre) VALUES (:codigo, :codigo) RETURNING id")
            .setParameter("codigo", "REFRESH-" + System.nanoTime())
            .getSingleResult()).intValue();
        Usuario usuario = new Usuario("Usuario prueba", "refresh-" + System.nanoTime() + "@example.com", localId);
        em.persist(usuario);
        em.flush();
        return usuario.getId();
    }
}
