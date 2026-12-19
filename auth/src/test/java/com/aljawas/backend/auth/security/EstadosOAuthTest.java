package com.aljawas.backend.auth.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EstadosOAuthTest {

    private EstadosOAuth estados;
    private Instant ahora;

    @BeforeEach
    void setUp() {
        ahora = Instant.parse("2026-12-19T10:00:00Z");
        estados = new EstadosOAuth();
        fijarReloj();
    }

    @Test
    void unStateEmitidoSirveUnaSolaVez() {
        String state = estados.emitir("google", "disp-1");

        assertTrue(estados.consumir(state, "google", "disp-1"));
        assertFalse(estados.consumir(state, "google", "disp-1"));
    }

    @Test
    void rechazaOtroDispositivoYLoInvalida() {
        String state = estados.emitir("google", "disp-atacante");

        assertFalse(estados.consumir(state, "google", "disp-victima"));
        assertFalse(estados.consumir(state, "google", "disp-atacante"));
    }

    @Test
    void rechazaOtroProveedor() {
        String state = estados.emitir("google", "disp-1");

        assertFalse(estados.consumir(state, "facebook", "disp-1"));
    }

    @Test
    void rechazaStatesCaducadosDesconocidosYNulos() {
        String state = estados.emitir("apple", "disp-1");
        avanzar(EstadosOAuth.VALIDEZ);

        assertFalse(estados.consumir(state, "apple", "disp-1"));
        assertFalse(estados.consumir("inventado", "apple", "disp-1"));
        assertFalse(estados.consumir(null, "apple", "disp-1"));
    }

    @Test
    void purgaLosCaducadosCuandoHayDemasiados() {
        for (int i = 0; i <= EstadosOAuth.MAX_ESTADOS_ANTES_DE_PURGAR; i++) {
            estados.emitir("google", "disp-" + i);
        }
        avanzar(EstadosOAuth.VALIDEZ.plus(Duration.ofSeconds(1)));

        estados.emitir("google", "nuevo");

        assertEquals(1, estados.pendientesEnMemoria());
    }

    private void avanzar(Duration d) {
        ahora = ahora.plus(d);
        fijarReloj();
    }

    private void fijarReloj() {
        estados.reloj = Clock.fixed(ahora, ZoneOffset.UTC);
    }
}
