package com.aljawas.backend.auth.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public class RefreshTokenRequest {
    
    @JsonProperty("refresh_token")
    public String refreshToken;
    
    @JsonProperty("dispositivo_id")
    public String dispositivoId;
    
    public RefreshTokenRequest() {}
    
    public RefreshTokenRequest(String refreshToken, String dispositivoId) {
        this.refreshToken = refreshToken;
        this.dispositivoId = dispositivoId;
    }
}
