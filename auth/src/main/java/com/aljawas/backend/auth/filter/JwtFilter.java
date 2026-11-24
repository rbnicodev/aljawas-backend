package com.aljawas.backend.auth.filter;

import com.aljawas.backend.auth.annotation.Secure;
import com.aljawas.backend.auth.dto.JwtPayload;
import com.aljawas.backend.auth.util.JwtValidator;
import jakarta.inject.Inject;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.Provider;
import org.jboss.logging.Logger;

/**
 * Filtro que valida JWT en cada request a endpoints protegidos con @Secure
 * Solo se aplica a métodos/clases anotadas con @Secure
 */
@Provider
@Secure
public class JwtFilter implements ContainerRequestFilter {
    
    private static final Logger log = Logger.getLogger(JwtFilter.class);
    private static final String AUTHORIZATION_HEADER = "Authorization";
    private static final String BEARER_PREFIX = "Bearer ";
    
    @Inject
    JwtValidator jwtValidator;
    
    @Override
    public void filter(ContainerRequestContext requestContext) {
        // Obtener header Authorization
        String authHeader = requestContext.getHeaderString(AUTHORIZATION_HEADER);
        
        if (authHeader == null || !authHeader.startsWith(BEARER_PREFIX)) {
            log.debug("No valid Authorization header found");
            requestContext.abortWith(
                    Response.status(Response.Status.UNAUTHORIZED)
                    .entity("Missing or invalid Authorization header")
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
                        .entity("Invalid JWT token")
                        .build()
                );
                return;
            }
            
            log.debug("JWT validation successful for user: " + payload.sub);
            
            // Crear security context con la información del JWT
            requestContext.setSecurityContext(new JwtSecurityContext(payload));
            
        } catch (Exception e) {
            log.error("Error validating JWT", e);
            requestContext.abortWith(
                    Response.status(Response.Status.UNAUTHORIZED)
                    .entity("JWT validation error: " + e.getMessage())
                    .build()
            );
        }
    }
}
