package com.aljawas.backend.mesas.logic;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class ReglasMesaTest {

    @Test
    void precioEsMenuPorAdultoMasMenuPorNino() {
        BigDecimal adulto = new BigDecimal("18.50");
        assertEquals(new BigDecimal("37.00"), ReglasMesa.precioReserva(2, 0, adulto, new BigDecimal("5.00")));
        assertEquals(new BigDecimal("42.00"), ReglasMesa.precioReserva(2, 2, adulto, new BigDecimal("2.50")));
    }

    @Test
    void ninoConPrecioCeroNoCobra() {
        assertEquals(new BigDecimal("74.00"), ReglasMesa.precioReserva(4, 3, new BigDecimal("18.50"), BigDecimal.ZERO));
    }

    @Test
    void reservaSinAdultosSoloCobraNinos() {
        assertEquals(new BigDecimal("0.00"), ReglasMesa.precioReserva(0, 3, BigDecimal.ZERO, BigDecimal.ZERO));
    }

    @Test
    void aforoCeroNoTieneLimite() {
        assertTrue(ReglasMesa.cabeEnAforo(10_000, 500, 0));
    }

    @Test
    void aforoAceptaExactamenteElLimiteYRechazaUnoMas() {
        assertTrue(ReglasMesa.cabeEnAforo(38, 2, 40));
        assertFalse(ReglasMesa.cabeEnAforo(39, 2, 40));
    }

    @Test
    void plazoSeCumpleHastaLasHorasLimiteYNoDespues() {
        LocalDateTime inicio = LocalDateTime.of(2026, 11, 26, 21, 0);
        assertTrue(ReglasMesa.dentroDePlazo(LocalDateTime.of(2026, 11, 25, 20, 59), inicio, 24));
        assertFalse(ReglasMesa.dentroDePlazo(LocalDateTime.of(2026, 11, 25, 21, 0), inicio, 24));
    }

    @Test
    void limiteCeroPermiteHastaElInicioDelTurno() {
        LocalDateTime inicio = LocalDateTime.of(2026, 11, 26, 21, 0);
        assertTrue(ReglasMesa.dentroDePlazo(LocalDateTime.of(2026, 11, 26, 20, 59), inicio, 0));
        assertFalse(ReglasMesa.dentroDePlazo(inicio, inicio, 0));
    }

    @Test
    void modoEdicion_libreAntesDelLimiteDeBorrado() {
        LocalDateTime inicio = LocalDateTime.of(2026, 11, 26, 21, 0);
        assertEquals(ReglasMesa.ModoEdicion.LIBRE,
            ReglasMesa.modoEdicion(LocalDateTime.of(2026, 11, 20, 12, 0), inicio, 72, 24));
    }

    @Test
    void modoEdicion_soloAumentarEntreLimiteDeBorradoYDeEdicion() {
        LocalDateTime inicio = LocalDateTime.of(2026, 11, 26, 21, 0);
        assertEquals(ReglasMesa.ModoEdicion.SOLO_AUMENTAR,
            ReglasMesa.modoEdicion(LocalDateTime.of(2026, 11, 24, 12, 0), inicio, 72, 24));
    }

    @Test
    void modoEdicion_cerradaPasadoElLimiteDeEdicion() {
        LocalDateTime inicio = LocalDateTime.of(2026, 11, 26, 21, 0);
        assertEquals(ReglasMesa.ModoEdicion.CERRADA,
            ReglasMesa.modoEdicion(LocalDateTime.of(2026, 11, 25, 22, 0), inicio, 72, 24));
    }

    @Test
    void conLimiteDeEdicionMayorQueElDeBorradoElCierreMandaSobreElBorrado() {
        LocalDateTime inicio = LocalDateTime.of(2030, 1, 10, 14, 0);
        // 30 días antes: dentro del límite de borrado (24 h) pero fuera del de edición (1000 h)
        assertEquals(ReglasMesa.ModoEdicion.CERRADA,
            ReglasMesa.modoEdicion(inicio.minusDays(30), inicio, 24, 1000));
    }

    @Test
    void elAvisoDePlazoSaleCincoHorasAntesONuncaDeNoche() {
        LocalDateTime dia = LocalDateTime.of(2030, 1, 10, 0, 0);
        assertEquals(dia.withHour(16), ReglasMesa.momentoDeAvisar(dia.withHour(21)));
        assertEquals(dia.withHour(10), ReglasMesa.momentoDeAvisar(dia.withHour(15)));
        // A las 9:00 sería temprano y a las 23:00 tarde
        assertEquals(dia.minusDays(1).withHour(20), ReglasMesa.momentoDeAvisar(dia.withHour(14)));
        assertEquals(dia.minusDays(1).withHour(20), ReglasMesa.momentoDeAvisar(dia.withHour(4)));
    }
}
