package com.aljawas.backend.auth.oauth;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Info del usuario desde Facebook Graph API
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class FacebookUserInfo {
    
    @JsonProperty("id")
    public String id;
    
    @JsonProperty("email")
    public String email;
    
    @JsonProperty("name")
    public String name;
    
    @JsonProperty("picture")
    public Picture picture;
    
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Picture {
        @JsonProperty("data")
        public PictureData data;
        
        @JsonIgnoreProperties(ignoreUnknown = true)
        public static class PictureData {
            @JsonProperty("url")
            public String url;
        }
    }
    
    public FacebookUserInfo() {}
}
