package com.aljawas.backend.auth.service;

import io.quarkus.runtime.StartupEvent;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Da a la cuenta god de las migraciones (god@aljawas.local, sin contraseña) el email real de quien administra la
 * plataforma ({@code ALJAWAS_GOD_EMAIL}). Después entra con «¿Has olvidado la contraseña?»: así no hay que poner
 * ninguna contraseña en el servidor. Si el email no cambia, no hace nada.
 */
@ApplicationScoped
public class CuentaGod {

    private static final Logger log = Logger.getLogger(CuentaGod.class);

    @Inject
    EntityManager em;

    @ConfigProperty(name = "aljawas.god.email")
    Optional<String> emailConfigurado;

    @Transactional
    void alArrancar(@Observes StartupEvent evento) {
        emailConfigurado.ifPresent(this::asignarEmail);
    }

    /** Devuelve si ha cambiado el email. */
    @Transactional
    public boolean asignarEmail(String valor) {
        String email = valor.trim().toLowerCase(Locale.ROOT);
        if (!email.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")) {
            log.error("ALJAWAS_GOD_EMAIL no es un email válido: no se cambia la cuenta god");
            return false;
        }
        List<?> actuales = em.createNativeQuery("SELECT es_god FROM usuarios WHERE lower(email) = :email")
            .setParameter("email", email).getResultList();
        if (!actuales.isEmpty()) {
            if (!Boolean.TRUE.equals(actuales.getFirst())) {
                log.error("ALJAWAS_GOD_EMAIL ya es el email de un socio: la cuenta god necesita uno distinto "
                    + "(en Gmail vale un alias, p. ej. nombre+god@gmail.com)");
            }
            return false;
        }
        List<?> cuentas = em.createNativeQuery("SELECT id FROM usuarios WHERE es_god ORDER BY id LIMIT 1").getResultList();
        if (cuentas.isEmpty()) {
            log.error("No hay cuenta god a la que asignar ALJAWAS_GOD_EMAIL");
            return false;
        }
        int id = ((Number) cuentas.getFirst()).intValue();
        // Cambia de manos: quien la usara antes pierde el acceso (contraseña, enlaces pendientes, cuentas y sesiones)
        em.createNativeQuery("UPDATE usuarios SET email = :email, contrasena_hash = NULL WHERE id = :id")
            .setParameter("email", email).setParameter("id", id).executeUpdate();
        for (String tabla : List.of("tokens_contrasena", "oauth_tokens", "refresh_tokens")) {
            em.createNativeQuery("DELETE FROM " + tabla + " WHERE usuario_id = :id").setParameter("id", id).executeUpdate();
        }
        log.info("Email de la cuenta god actualizado. Pon la contraseña con «¿Has olvidado la contraseña?»");
        return true;
    }
}
