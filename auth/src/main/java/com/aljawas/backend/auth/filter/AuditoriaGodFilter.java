package com.aljawas.backend.auth.filter;

import com.aljawas.backend.auth.service.AuditoriaGodService;
import jakarta.inject.Inject;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerResponseContext;
import jakarta.ws.rs.container.ContainerResponseFilter;
import jakarta.ws.rs.ext.Provider;
import org.jboss.logging.Logger;

/**
 * Anota todo lo que cambia el usuario god, sin que cada endpoint tenga que acordarse. No se guarda el cuerpo de la
 * petición, que puede llevar datos personales (el email del administrador invitado). Lo de su propia cuenta no se anota.
 */
@Provider
public class AuditoriaGodFilter implements ContainerResponseFilter {

    private static final Logger log = Logger.getLogger(AuditoriaGodFilter.class);

    @Inject
    AuditoriaGodService auditoria;

    @Inject
    DetalleAuditoria detalle;

    @Override
    public void filter(ContainerRequestContext peticion, ContainerResponseContext respuesta) {
        if (peticion.getSecurityContext() == null
                || !(peticion.getSecurityContext().getUserPrincipal() instanceof JwtSecurityContext.JwtPrincipal p)
                || !Boolean.TRUE.equals(p.isGod())) {
            return;
        }
        String ruta = peticion.getUriInfo().getPath();
        if ("GET".equals(peticion.getMethod()) || respuesta.getStatus() / 100 != 2
                || ruta.startsWith("/api/auth/") || ruta.startsWith("/api/users/me")) {
            return;
        }
        try {
            auditoria.registrar(p.getUserId(), localDe(peticion, ruta), peticion.getMethod(), ruta,
                detalle.antes(), detalle.despues());
        } catch (RuntimeException e) {
            // El cambio ya está hecho: un fallo al anotarlo no debe devolver un error que invite a repetirlo
            log.errorf(e, "No se pudo anotar en la auditoría: %s %s", peticion.getMethod(), ruta);
        }
    }

    /** El de /api/locales/{id}… o el de ?localId=; null si el cambio es de toda la plataforma. */
    private static Integer localDe(ContainerRequestContext peticion, String ruta) {
        String id = ruta.startsWith("/api/locales/") ? peticion.getUriInfo().getPathParameters().getFirst("id")
            : peticion.getUriInfo().getQueryParameters().getFirst("localId");
        try {
            return id == null ? null : Integer.valueOf(id);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
