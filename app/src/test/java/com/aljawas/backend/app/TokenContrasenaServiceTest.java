package com.aljawas.backend.app;

import com.aljawas.backend.auth.service.TokenContrasenaService;
import com.aljawas.backend.users.model.Usuario;
import io.quarkus.mailer.Mail;
import io.quarkus.mailer.MockMailbox;
import io.quarkus.test.TestTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@QuarkusTest
class TokenContrasenaServiceTest {

    private static final Pattern TOKEN = Pattern.compile("token=([A-Za-z0-9_-]+)");

    @Inject
    TokenContrasenaService tokens;

    @Inject
    MockMailbox mailbox;

    @PersistenceContext
    EntityManager em;

    @BeforeEach
    void limpiarBuzon() {
        mailbox.clear();
    }

    @Test
    @TestTransaction
    void recuperacionEnviaEnlaceYElTokenSoloSirveUnaVez() {
        String email = "recupera-" + System.nanoTime() + "@example.com";
        crearUsuario(email);

        // Escrito con mayúsculas también vale
        tokens.solicitarRecuperacion(email.replace("recupera", "Recupera"));
        assertEquals(true, requiereCambio(email));

        String token = tokenDelEmail(email.replace("recupera", "Recupera"));
        assertTrue(tokens.restablecer(token, "nueva-clave-123"));
        assertFalse(tokens.restablecer(token, "otra-clave-456"));
        assertEquals(false, requiereCambio(email));
    }

    @Test
    @TestTransaction
    void restablecerRevocaRefreshTokensDelUsuario() {
        String email = "revoca-" + System.nanoTime() + "@example.com";
        crearUsuario(email);
        em.createNativeQuery("""
                INSERT INTO refresh_tokens (usuario_id, token, dispositivo_id, creado_en, expira_en, est_activo)
                VALUES ((SELECT id FROM usuarios WHERE email = :email), :token, 'dispositivo-test',
                        now(), now() + INTERVAL '7 days', true)
                """)
            .setParameter("email", email)
            .setParameter("token", "refresh-" + System.nanoTime())
            .executeUpdate();
        tokens.solicitarRecuperacion(email);
        String token = tokenDelEmail(email);

        assertTrue(tokens.restablecer(token, "nueva-clave-123"));

        assertEquals(0L, ((Number) em.createNativeQuery(
                "SELECT COUNT(*) FROM refresh_tokens rt JOIN usuarios u ON u.id = rt.usuario_id "
                + "WHERE u.email = :email AND rt.est_activo = true")
            .setParameter("email", email)
            .getSingleResult()).longValue());
    }

    @Test
    @TestTransaction
    void enlaceCaducadoNoPermiteRestablecer() {
        String email = "caduca-" + System.nanoTime() + "@example.com";
        crearUsuario(email);
        tokens.solicitarRecuperacion(email);
        String token = tokenDelEmail(email);

        em.createNativeQuery("UPDATE tokens_contrasena SET expira_en = now() - INTERVAL '1 hour' "
                + "WHERE usuario_id = (SELECT id FROM usuarios WHERE email = :email)")
            .setParameter("email", email)
            .executeUpdate();
        em.clear();

        assertFalse(tokens.restablecer(token, "nueva-clave-123"));
    }

    @Test
    @TestTransaction
    void emailDesconocidoNoEnviaNada() {
        tokens.solicitarRecuperacion("nadie-" + System.nanoTime() + "@example.com");

        assertEquals(0, mailbox.getTotalMessagesSent());
    }

    private void crearUsuario(String email) {
        Integer localId = ((Number) em.createNativeQuery(
                "INSERT INTO locales (codigo, nombre) VALUES (:codigo, :codigo) RETURNING id")
            .setParameter("codigo", "TOKEN-" + System.nanoTime())
            .getSingleResult()).intValue();
        em.persist(new Usuario("Usuario prueba", email, localId));
        em.flush();
    }

    private boolean requiereCambio(String email) {
        return (Boolean) em.createNativeQuery(
                "SELECT requiere_cambio_contraseña FROM usuarios WHERE email = :email")
            .setParameter("email", email)
            .getSingleResult();
    }

    private String tokenDelEmail(String email) {
        List<Mail> enviados = mailbox.getMailsSentTo(email);
        assertEquals(1, enviados.size());
        Matcher matcher = TOKEN.matcher(enviados.get(0).getText());
        assertTrue(matcher.find(), "El email debe incluir el enlace con el token");
        return matcher.group(1);
    }
}
