package com.aljawas.backend.mail;

import io.quarkus.mailer.Mail;
import io.quarkus.mailer.Mailer;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.jboss.logging.Logger;

/**
 * Envío de emails transaccionales (alta de usuario, recuperación de contraseña, ...).
 * La configuración SMTP vive en las propiedades {@code quarkus.mailer.*}.
 */
@ApplicationScoped
public class EmailService {

    private static final Logger log = Logger.getLogger(EmailService.class);

    @Inject
    Mailer mailer;

    /**
     * Envía un email con versión HTML y texto plano. Lanza {@link EmailException} si el envío falla.
     */
    public void enviar(String destinatario, String asunto, String cuerpoHtml, String cuerpoTexto) {
        requerirTexto(destinatario, "destinatario");
        requerirTexto(asunto, "asunto");
        requerirTexto(cuerpoHtml, "cuerpoHtml");

        Mail mail = Mail.withHtml(destinatario.trim(), asunto, cuerpoHtml);
        if (cuerpoTexto != null && !cuerpoTexto.isBlank()) {
            mail.setText(cuerpoTexto);
        }
        try {
            mailer.send(mail);
            log.infof("Email enviado (asunto: %s)", asunto);
        } catch (RuntimeException e) {
            throw new EmailException("No se pudo enviar el email: " + asunto, e);
        }
    }

    private static void requerirTexto(String valor, String campo) {
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException(campo + " es obligatorio");
        }
    }
}
