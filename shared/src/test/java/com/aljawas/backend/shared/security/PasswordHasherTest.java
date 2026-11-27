package com.aljawas.backend.shared.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PasswordHasherTest {

    @Test
    void verificaLaContrasenaCorrectaYRechazaLaIncorrecta() {
        String hash = PasswordHasher.hash("secreto123");

        assertTrue(PasswordHasher.verificar("secreto123", hash));
        assertFalse(PasswordHasher.verificar("secreto124", hash));
    }

    @Test
    void usaSalAleatoriaParaCadaHash() {
        assertNotEquals(PasswordHasher.hash("secreto123"), PasswordHasher.hash("secreto123"));
    }

    @Test
    void noGuardaLaContrasenaEnClaro() {
        assertFalse(PasswordHasher.hash("secreto123").contains("secreto123"));
    }

    @Test
    void rechazaHashMalformadosOSinContrasena() {
        assertFalse(PasswordHasher.verificar("secreto123", null));
        assertFalse(PasswordHasher.verificar("secreto123", "texto-plano"));
        assertFalse(PasswordHasher.verificar("secreto123", "pbkdf2_sha256$x$!!$!!"));
        assertFalse(PasswordHasher.verificar(null, PasswordHasher.hash("secreto123")));
    }
}
