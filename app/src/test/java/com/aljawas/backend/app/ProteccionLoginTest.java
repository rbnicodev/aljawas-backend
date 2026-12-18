package com.aljawas.backend.app;

import com.aljawas.backend.auth.service.PasswordAuthService;
import com.aljawas.backend.auth.service.TokenContrasenaService;
import com.aljawas.backend.shared.security.PasswordHasher;
import com.aljawas.backend.users.dto.ActualizarUsuarioDto;
import com.aljawas.backend.users.model.Usuario;
import com.aljawas.backend.users.service.UsuarioService;
import io.quarkus.mailer.MockMailbox;
import io.quarkus.test.TestTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.Test;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@QuarkusTest
class ProteccionLoginTest {

    private static final String CLAVE = "clave-correcta-1";

    @Inject
    PasswordAuthService passwordAuth;

    @Inject
    TokenContrasenaService tokens;

    @Inject
    UsuarioService usuarios;

    @Inject
    MockMailbox mailbox;

    @PersistenceContext
    EntityManager em;

    @Test
    @TestTransaction
    void trasCincoFallosLaCuentaSeBloqueaTemporalmenteAunqueLaClaveSeaCorrecta() {
        String email = crearUsuario("bloqueo");
        for (int i = 0; i < 5; i++) {
            assertFalse(passwordAuth.autenticar(email, "mala").isPresent());
        }

        assertFalse(passwordAuth.autenticar(email, CLAVE).isPresent());

        ejecutar("UPDATE usuarios SET bloqueado_hasta = now() - INTERVAL '1 minute' WHERE email = :email", email);
        assertTrue(passwordAuth.autenticar(email, CLAVE).isPresent());
    }

    @Test
    @TestTransaction
    void unLoginCorrectoReiniciaElContadorDeFallos() {
        String email = crearUsuario("contador");
        for (int i = 0; i < 4; i++) {
            passwordAuth.autenticar(email, "mala");
        }
        assertTrue(passwordAuth.autenticar(email, CLAVE).isPresent());

        for (int i = 0; i < 4; i++) {
            passwordAuth.autenticar(email, "mala");
        }
        assertTrue(passwordAuth.autenticar(email, CLAVE).isPresent());
    }

    @Test
    @TestTransaction
    void elBloqueoManualNoCaducaNiLoLevantaRestablecerLaContrasena() {
        String email = crearUsuario("manual");
        Integer id = idDe(email);
        usuarios.actualizarPorAdmin(id, new ActualizarUsuarioDto(null, null, null, null, null, true));
        em.flush();

        assertFalse(passwordAuth.autenticar(email, CLAVE).isPresent());

        mailbox.clear();
        tokens.solicitarRecuperacion(email);
        assertTrue(tokens.restablecer(tokenDelEmail(email), CLAVE));
        assertFalse(passwordAuth.autenticar(email, CLAVE).isPresent());
    }

    @Test
    @TestTransaction
    void elAdministradorDesbloqueaLaCuentaBloqueadaPorIntentos() {
        String email = crearUsuario("desbloqueo");
        for (int i = 0; i < 5; i++) {
            passwordAuth.autenticar(email, "mala");
        }
        assertTrue(usuarios.convertirADto(usuarios.cargar(idDe(email))).getBloqueadoHasta() != null);

        usuarios.actualizarPorAdmin(idDe(email), new ActualizarUsuarioDto(null, null, null, null, null, false));
        em.flush();

        assertTrue(passwordAuth.autenticar(email, CLAVE).isPresent());
    }

    @Test
    void recuperarContrasenaDevuelve429AlSuperarElLimitePorEmail() {
        String email = "limite-" + System.nanoTime() + "@example.com";
        for (int i = 0; i < 10; i++) {
            given().contentType(ContentType.JSON).body("{\"email\":\"" + email + "\"}")
                .when().post("/api/auth/recuperar-contrasena")
                .then().statusCode(204);
        }

        given().contentType(ContentType.JSON).body("{\"email\":\"" + email + "\"}")
            .when().post("/api/auth/recuperar-contrasena")
            .then().statusCode(429).header("Retry-After", notNullValue());
    }

    private String crearUsuario(String prefijo) {
        String email = prefijo + "-" + System.nanoTime() + "@example.com";
        Integer localId = ((Number) em.createNativeQuery(
                "INSERT INTO locales (codigo, nombre) VALUES (:codigo, :codigo) RETURNING id")
            .setParameter("codigo", "LOGIN-" + System.nanoTime())
            .getSingleResult()).intValue();
        em.persist(new Usuario("Usuario prueba", email, localId));
        em.flush();
        em.createNativeQuery("UPDATE usuarios SET contrasena_hash = :hash WHERE email = :email")
            .setParameter("hash", PasswordHasher.hash(CLAVE))
            .setParameter("email", email)
            .executeUpdate();
        em.clear();
        return email;
    }

    private Integer idDe(String email) {
        return ((Number) em.createNativeQuery("SELECT id FROM usuarios WHERE email = :email")
            .setParameter("email", email).getSingleResult()).intValue();
    }

    private void ejecutar(String sql, String email) {
        em.createNativeQuery(sql).setParameter("email", email).executeUpdate();
        em.clear();
    }

    private String tokenDelEmail(String email) {
        Matcher m = Pattern.compile("token=([A-Za-z0-9_-]+)").matcher(mailbox.getMailsSentTo(email).get(0).getText());
        assertTrue(m.find());
        return m.group(1);
    }
}
