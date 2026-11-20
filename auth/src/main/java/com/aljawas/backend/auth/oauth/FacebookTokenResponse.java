package com.aljawas.backend.auth.oauth;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Response de Facebook después de intercambiar code por token
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class FacebookTokenResponse {
    
    @JsonProperty("access_token")
    public String accessToken;
    
    @JsonProperty("token_type")
    public String tokenType;
    
    @JsonProperty("expires_in")
    public Integer expiresIn;
    
    public FacebookTokenResponse() {}
}
