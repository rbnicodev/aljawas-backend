package com.aljawas.backend.auth.security;

import com.aljawas.backend.shared.ajustes.Ajuste;
import com.aljawas.backend.shared.ajustes.Ajustes;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LimitadorPeticionesTest {

    private LimitadorPeticiones limitador;
    private Instant ahora;

    @BeforeEach
    void setUp() {
        ahora = Instant.parse("2026-12-19T10:00:00Z");
        limitador = new LimitadorPeticiones();
        limitador.ajustes = new Ajustes() {
            @Override
            public int entero(Ajuste ajuste) {
                return switch (ajuste) {
                    case LIMITE_VENTANA_MINUTOS -> 15;
                    case LIMITE_POR_IP -> 3;
                    case LIMITE_POR_EMAIL -> 2;
                    default -> throw new IllegalArgumentException(ajuste.clave);
                };
            }
        };
        fijarReloj();
    }

    @Test
    void permiteHastaElMaximoPorIpYLuegoDevuelveLaEspera() {
        for (int i = 0; i < 3; i++) {
            assertEquals(Duration.ZERO, limitador.registrar("login", "1.2.3.4", null));
        }
        avanzar(Duration.ofMinutes(5));

        assertEquals(Duration.ofMinutes(10), limitador.registrar("login", "1.2.3.4", null));
    }

    @Test
    void elLimitePorEmailAplicaAunqueCambieLaIp() {
        assertEquals(Duration.ZERO, limitador.registrar("login", "1.1.1.1", "Ana@Example.com"));
        assertEquals(Duration.ZERO, limitador.registrar("login", "2.2.2.2", "ana@example.com "));

        assertTrue(limitador.registrar("login", "3.3.3.3", "ana@example.com").compareTo(Duration.ZERO) > 0);
    }

    @Test
    void laVentanaSeReiniciaAlCaducar() {
        for (int i = 0; i < 4; i++) {
            limitador.registrar("login", "1.2.3.4", null);
        }
        avanzar(Duration.ofMinutes(15));

        assertEquals(Duration.ZERO, limitador.registrar("login", "1.2.3.4", null));
    }

    @Test
    void cadaOperacionTieneSuPropioContador() {
        for (int i = 0; i < 3; i++) {
            limitador.registrar("login", "1.2.3.4", null);
        }

        assertEquals(Duration.ZERO, limitador.registrar("recuperar", "1.2.3.4", null));
    }

    @Test
    void purgaLasVentanasCaducadasCuandoHayDemasiadasClaves() {
        for (int i = 0; i <= LimitadorPeticiones.MAX_CLAVES_ANTES_DE_PURGAR; i++) {
            limitador.registrar("login", "ip-" + i, null);
        }
        avanzar(Duration.ofMinutes(16));

        limitador.registrar("login", "nueva", null);

        assertEquals(1, limitador.clavesEnMemoria());
    }

    private void avanzar(Duration duracion) {
        ahora = ahora.plus(duracion);
        fijarReloj();
    }

    private void fijarReloj() {
        limitador.reloj = Clock.fixed(ahora, ZoneOffset.UTC);
    }
}
