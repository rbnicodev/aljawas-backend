package com.aljawas.backend.auth.oauth;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Info del usuario desde Google UserInfo endpoint
 * https://developers.google.com/identity/protocols/oauth2/web
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class GoogleUserInfo {
    
    @JsonProperty("sub")
    public String sub;  // Unique identifier for user
    
    @JsonProperty("email")
    public String email;
    
    @JsonProperty("email_verified")
    public Boolean emailVerified;
    
    @JsonProperty("name")
    public String name;
    
    @JsonProperty("picture")
    public String picture;
    
    @JsonProperty("given_name")
    public String givenName;
    
    @JsonProperty("family_name")
    public String familyName;
    
    @JsonProperty("locale")
    public String locale;
    
    public GoogleUserInfo() {}
}
