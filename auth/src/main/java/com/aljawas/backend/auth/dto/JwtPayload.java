package com.aljawas.backend.auth.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.Set;

/**
 * Payload extraído y validado de un JWT
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class JwtPayload {
    
    public Integer sub;              // User ID
    public String email;             // User email
    public Integer local_id;         // Local ID
    public Boolean es_god;           // Is god user
    public Set<String> roles;        // User roles
    public String dispositivo_id;    // Device ID
    public Long exp;                 // Expiration time
    public Long iat;                 // Issued at
    
    public JwtPayload() {}
    
    public JwtPayload(Integer sub, String email, Integer local_id, 
                     Boolean es_god, Set<String> roles, String dispositivo_id,
                     Long exp, Long iat) {
        this.sub = sub;
        this.email = email;
        this.local_id = local_id;
        this.es_god = es_god;
        this.roles = roles;
        this.dispositivo_id = dispositivo_id;
        this.exp = exp;
        this.iat = iat;
    }
    
    @Override
    public String toString() {
        return "JwtPayload{" +
                "sub=" + sub +
                ", email='" + email + '\'' +
                ", local_id=" + local_id +
                ", es_god=" + es_god +
                ", roles=" + roles +
                ", dispositivo_id='" + dispositivo_id + '\'' +
                ", exp=" + exp +
                ", iat=" + iat +
                '}';
    }
}
