package com.aljawas.backend.auth.oauth;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Info del usuario extraída del id_token de Apple
 * El id_token es un JWT que contiene la información del usuario
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class AppleUserInfo {
    
    @JsonProperty("sub")
    public String sub;  // Unique identifier for user
    
    @JsonProperty("email")
    public String email;
    
    @JsonProperty("email_verified")
    public Boolean emailVerified;
    
    @JsonProperty("aud")
    public String audience;
    
    @JsonProperty("iss")
    public String issuer;
    
    @JsonProperty("iat")
    public Long issuedAt;
    
    @JsonProperty("exp")
    public Long expiresAt;
    
    // Apple puede enviar email y full name en request body, no en JWT
    // Ver: https://developer.apple.com/documentation/sign_in_with_apple/request
    public String fullName;
    
    public AppleUserInfo() {}
}
