package com.aljawas.backend.notificaciones.service;

import org.junit.jupiter.api.Test;

import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECPrivateKeySpec;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Con el ejemplo del RFC 8291, apéndice A: mismas claves y sal, mismo resultado byte a byte. */
class CifradoPushTest {

    private static final String NAVEGADOR =
        "BCVxsr7N_eNgVRqvHtD0zTZsEc6-VV-JvLexhqUzORcxaOzi6-AYWXvTBHm4bjyPjs7Vd8pZGH6SRpkNtoIAiw4";

    @Test
    void ejemploDelRfc8291() throws Exception {
        ECPublicKey publica = CifradoPush.clavePublica(b64(
            "BP4z9KsN6nGRTbVYI_c7VJSPQTBtkgcy27mlmlMoZIIgDll6e3vCYLocInmYWAmS6TlzAC8wEqKK6PBru3jl7A8"));
        KeyPair servidor = new KeyPair(publica, KeyFactory.getInstance("EC").generatePrivate(new ECPrivateKeySpec(
            new BigInteger(1, b64("yfWPiYE-n46HLnH0KqZOF1fJJU3MYrct3AELtAQ-oRw")), publica.getParams())));

        byte[] cifrado = CifradoPush.cifrar("When I grow up, I want to be a watermelon".getBytes(StandardCharsets.UTF_8),
            b64(NAVEGADOR), b64("BTBZMqHH6r4Tts7J_aSIgg"), servidor, b64("DGv6ra1nlYgDCS1FRnbzlw"));

        assertEquals("DGv6ra1nlYgDCS1FRnbzlwAAEABBBP4z9KsN6nGRTbVYI_c7VJSPQTBtkgcy27mlmlMoZIIgDll6e3vCYLocInmYWAmS6Tlz"
            + "AC8wEqKK6PBru3jl7A_yl95bQpu6cVPTpK4Mqgkf1CXztLVBSt2Ks3oZwbuwXPXLWyouBWLVWGNWQexSgSxsj_Qulcy4a-fN",
            Base64.getUrlEncoder().withoutPadding().encodeToString(cifrado));
    }

    @Test
    void rechazaClavesFueraDeLaCurva() {
        byte[] clave = b64(NAVEGADOR);
        clave[64] ^= 1;
        assertThrows(GeneralSecurityException.class, () -> CifradoPush.clavePublica(clave));
        assertThrows(GeneralSecurityException.class, () -> CifradoPush.clavePublica(new byte[10]));
    }

    private static byte[] b64(String s) {
        return Base64.getUrlDecoder().decode(s);
    }
}
