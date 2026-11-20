package com.aljawas.backend.auth.oauth;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Response de Apple después de intercambiar code por token
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class AppleTokenResponse {
    
    @JsonProperty("access_token")
    public String accessToken;
    
    @JsonProperty("token_type")
    public String tokenType;
    
    @JsonProperty("expires_in")
    public Integer expiresIn;
    
    @JsonProperty("refresh_token")
    public String refreshToken;
    
    @JsonProperty("id_token")
    public String idToken;
    
    public AppleTokenResponse() {}
}
