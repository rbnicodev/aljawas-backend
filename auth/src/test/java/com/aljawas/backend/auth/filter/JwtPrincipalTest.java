package com.aljawas.backend.auth.filter;

import com.aljawas.backend.auth.dto.JwtPayload;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("JwtPrincipal.puedeAccederA")
class JwtPrincipalTest {

    private static JwtSecurityContext.JwtPrincipal principal(Integer localId, boolean god) {
        JwtPayload payload = new JwtPayload();
        payload.sub = 7;
        payload.local_id = localId;
        payload.es_god = god;
        return new JwtSecurityContext.JwtPrincipal(payload);
    }

    @Test
    @DisplayName("usuario de local 1 accede a su propio local")
    void accedeASuLocal() {
        assertTrue(principal(1, false).puedeAccederA(1));
    }

    @Test
    @DisplayName("usuario de local 1 es rechazado en local 2")
    void rechazaOtroLocal() {
        assertFalse(principal(1, false).puedeAccederA(2));
    }

    @Test
    @DisplayName("usuario sin local_id es rechazado en cualquier local")
    void rechazaSinLocal() {
        assertFalse(principal(null, false).puedeAccederA(1));
        assertFalse(principal(null, false).puedeAccederA(null));
    }

    @Test
    @DisplayName("god no accede a los datos de ningún local")
    void godNoAccedeALosLocales() {
        assertFalse(principal(null, true).puedeAccederA(2));
        assertFalse(principal(null, true).tienePermiso("payments.listar"));
    }
}
