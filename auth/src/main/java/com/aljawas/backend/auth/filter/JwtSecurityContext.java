package com.aljawas.backend.auth.filter;

import com.aljawas.backend.auth.dto.JwtPayload;
import jakarta.ws.rs.core.SecurityContext;
import java.security.Principal;

/**
 * SecurityContext implementado para JWT
 */
public class JwtSecurityContext implements SecurityContext {
    
    private final JwtPayload payload;
    private final JwtPrincipal principal;
    
    public JwtSecurityContext(JwtPayload payload) {
        this.payload = payload;
        this.principal = new JwtPrincipal(payload);
    }
    
    @Override
    public Principal getUserPrincipal() {
        return principal;
    }
    
    @Override
    public boolean isUserInRole(String permission) {
        return payload.permissions != null && payload.permissions.contains(permission);
    }
    
    @Override
    public boolean isSecure() {
        return true;
    }
    
    @Override
    public String getAuthenticationScheme() {
        return "JWT";
    }
    
    public JwtPayload getPayload() {
        return payload;
    }
    
    /**
     * Principal basado en JWT
     */
    public static class JwtPrincipal implements Principal {
        private final JwtPayload payload;
        
        public JwtPrincipal(JwtPayload payload) {
            this.payload = payload;
        }
        
        @Override
        public String getName() {
            return payload.email;
        }
        
        public Integer getUserId() {
            return payload.sub;
        }
        
        public Integer getLocalId() {
            return payload.local_id;
        }
        
        public Boolean isGod() {
            return payload.es_god;
        }

        /** El god accede a cualquier local; el resto solo al local de su token. */
        public boolean puedeAccederA(Integer localId) {
            return Boolean.TRUE.equals(payload.es_god)
                || (localId != null && localId.equals(payload.local_id));
        }
        
        /** Permiso del token (el god los tiene todos), con el mismo criterio que {@code @Secure}. */
        public boolean tienePermiso(String permiso) {
            return Boolean.TRUE.equals(payload.es_god)
                || (payload.permissions != null && payload.permissions.contains(permiso));
        }

        public JwtPayload getPayload() {
            return payload;
        }
    }
}
