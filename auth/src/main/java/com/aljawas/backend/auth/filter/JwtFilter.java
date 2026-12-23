package com.aljawas.backend.auth.filter;

import com.aljawas.backend.auth.annotation.Secure;
import com.aljawas.backend.auth.dto.JwtPayload;
import com.aljawas.backend.auth.util.JwtValidator;
import com.aljawas.backend.shared.ApiResponse;
import com.aljawas.backend.shared.error.CodigosError;
import jakarta.inject.Inject;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;
import jakarta.ws.rs.container.ResourceInfo;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.Provider;
import org.jboss.logging.Logger;

import java.util.Arrays;

/**
 * Filtro que valida JWT en cada request a endpoints protegidos con @Secure
 * Solo se aplica a métodos/clases anotadas con @Secure.
 * Además de validar el token, aplica {@code godOnly} y {@code permissions}: godOnly exige ser god;
 * permissions exige tener al menos uno de los permisos indicados. El usuario god solo pasa donde se le abre
 * expresamente ({@code godOnly} o {@code god = true}): no accede a los datos de los socios.
 */
@Provider
@Secure
public class JwtFilter implements ContainerRequestFilter {
    
    private static final Logger log = Logger.getLogger(JwtFilter.class);
    private static final String AUTHORIZATION_HEADER = "Authorization";
    private static final String BEARER_PREFIX = "Bearer ";
    
    @Inject
    JwtValidator jwtValidator;

    @Context
    ResourceInfo resourceInfo;
    
    @Override
    public void filter(ContainerRequestContext requestContext) {
        // Obtener header Authorization
        String authHeader = requestContext.getHeaderString(AUTHORIZATION_HEADER);
        
        if (authHeader == null || !authHeader.startsWith(BEARER_PREFIX)) {
            log.debug("No valid Authorization header found");
            requestContext.abortWith(
                    Response.status(Response.Status.UNAUTHORIZED)
                    .type(MediaType.APPLICATION_JSON)
                    .entity(ApiResponse.error(CodigosError.NO_AUTENTICADO, "No autenticado. Por favor inicia sesión"))
                    .build()
            );
            return;
        }
        
        // Extraer JWT (remover "Bearer " prefix)
        String jwt = authHeader.substring(BEARER_PREFIX.length());
        
        try {
            // Validar JWT
            JwtPayload payload = jwtValidator.parseAndValidate(jwt);
            
            if (payload == null) {
                log.debug("JWT validation failed: payload is null");
                requestContext.abortWith(
                        Response.status(Response.Status.UNAUTHORIZED)
                        .type(MediaType.APPLICATION_JSON)
                        .entity(ApiResponse.error(CodigosError.NO_AUTENTICADO, "No autenticado. Por favor inicia sesión"))
                        .build()
                );
                return;
            }
            
            log.debug("JWT validation successful for user: " + payload.sub);
            
            // Crear security context con la información del JWT
            requestContext.setSecurityContext(new JwtSecurityContext(payload));

            if (!autorizado(anotacionSecure(), payload)) {
                log.debug("Acceso denegado por permisos para user: " + payload.sub);
                requestContext.abortWith(
                        Response.status(Response.Status.FORBIDDEN)
                        .type(MediaType.APPLICATION_JSON)
                        .entity(ApiResponse.error(CodigosError.SIN_PERMISOS, "No tienes permisos para acceder a este recurso"))
                        .build()
                );
            }
            
        } catch (Exception e) {
            log.error("Error validating JWT", e);
            requestContext.abortWith(
                    Response.status(Response.Status.UNAUTHORIZED)
                    .type(MediaType.APPLICATION_JSON)
                    .entity(ApiResponse.error(CodigosError.NO_AUTENTICADO, "No autenticado. Por favor inicia sesión"))
                    .build()
            );
        }
    }

    private Secure anotacionSecure() {
        if (resourceInfo == null) {
            return null;
        }
        Secure secure = null;
        if (resourceInfo.getResourceMethod() != null) {
            secure = resourceInfo.getResourceMethod().getAnnotation(Secure.class);
        }
        if (secure == null && resourceInfo.getResourceClass() != null) {
            secure = resourceInfo.getResourceClass().getAnnotation(Secure.class);
        }
        return secure;
    }

    private static boolean autorizado(Secure secure, JwtPayload payload) {
        if (secure == null) {
            return true;
        }
        boolean esGod = Boolean.TRUE.equals(payload.es_god);
        if (esGod) {
            return secure.godOnly() || secure.god();
        }
        if (secure.godOnly()) {
            return false;
        }
        if (secure.permissions().length == 0) {
            return true;
        }
        return payload.permissions != null
                && Arrays.stream(secure.permissions()).anyMatch(payload.permissions::contains);
    }
}
