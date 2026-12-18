package com.aljawas.backend.mail;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.quarkus.mailer.Mail;
import io.quarkus.mailer.MockMailbox;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

@QuarkusTest
class EmailServiceTest {

    @Inject
    EmailService emailService;

    @Inject
    MockMailbox mailbox;

    @BeforeEach
    void limpiarBuzon() {
        mailbox.clear();
    }

    @Test
    void enviaHtmlYTextoAlDestinatario() {
        emailService.enviar("usuario@example.com", "Bienvenido", "<p>Hola</p>", "Hola");

        List<Mail> enviados = mailbox.getMailsSentTo("usuario@example.com");
        assertEquals(1, enviados.size());
        Mail mail = enviados.get(0);
        assertEquals("Bienvenido", mail.getSubject());
        assertTrue(mail.getHtml().contains("<p>Hola</p>"));
        assertEquals("Hola", mail.getText());
    }

    @Test
    void rechazaDestinatarioVacioSinEnviar() {
        assertThrows(IllegalArgumentException.class,
                () -> emailService.enviar("  ", "Asunto", "<p>x</p>", null));
        assertEquals(0, mailbox.getTotalMessagesSent());
    }
}
