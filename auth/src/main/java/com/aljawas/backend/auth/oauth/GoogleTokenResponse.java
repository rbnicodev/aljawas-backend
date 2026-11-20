package com.aljawas.backend.auth.oauth;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Response de Google después de intercambiar code por token
 * https://developers.google.com/identity/protocols/oauth2
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class GoogleTokenResponse {
    
    @JsonProperty("access_token")
    public String accessToken;
    
    @JsonProperty("expires_in")
    public Integer expiresIn;
    
    @JsonProperty("refresh_token")
    public String refreshToken;
    
    @JsonProperty("scope")
    public String scope;
    
    @JsonProperty("token_type")
    public String tokenType;
    
    @JsonProperty("id_token")
    public String idToken;
    
    public GoogleTokenResponse() {}
}
