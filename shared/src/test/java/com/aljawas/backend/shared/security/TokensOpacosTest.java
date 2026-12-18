package com.aljawas.backend.shared.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TokensOpacosTest {

    @Test
    void generaTokensDistintosYSeguroParaUrl() {
        String a = TokensOpacos.generar();
        String b = TokensOpacos.generar();

        assertNotEquals(a, b);
        assertEquals(43, a.length());
        assertTrue(a.matches("[A-Za-z0-9_-]+"));
    }

    @Test
    void elHashEsSha256EnHexadecimal() {
        assertEquals("2cf24dba5fb0a30e26e83b2ac5b9e29e1b161e5c1fa7425e73043362938b9824", TokensOpacos.hash("hello"));
    }
}
