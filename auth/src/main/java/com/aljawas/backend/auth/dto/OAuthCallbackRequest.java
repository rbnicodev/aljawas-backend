package com.aljawas.backend.auth.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public class OAuthCallbackRequest {
    
    @JsonProperty("code")
    public String code;
    
    @JsonProperty("state")
    public String state;
    
    @JsonProperty("dispositivo_id")
    public String dispositivoId;
    
    public OAuthCallbackRequest() {}
    
    public OAuthCallbackRequest(String code, String state, String dispositivoId) {
        this.code = code;
        this.state = state;
        this.dispositivoId = dispositivoId;
    }
}
