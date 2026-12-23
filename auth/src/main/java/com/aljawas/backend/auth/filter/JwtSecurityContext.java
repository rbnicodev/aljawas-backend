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

        /** Solo al local de su token. El god no tiene local: no accede a los datos de ninguno. */
        public boolean puedeAccederA(Integer localId) {
            return localId != null && localId.equals(payload.local_id);
        }
        
        /** Permiso del token. El god no tiene los de los socios. */
        public boolean tienePermiso(String permiso) {
            return payload.permissions != null && payload.permissions.contains(permiso);
        }

        public JwtPayload getPayload() {
            return payload;
        }
    }
}
