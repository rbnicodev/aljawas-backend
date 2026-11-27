package com.aljawas.backend.auth.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.Set;

public class LoginResponse {
    
    @JsonProperty("access_token")
    public String accessToken;
    
    @JsonProperty("refresh_token")
    public String refreshToken;
    
    @JsonProperty("token_type")
    public String tokenType = "Bearer";
    
    @JsonProperty("expires_in")
    public Long expiresIn = 3600L;  // 1 hora en segundos
    
    @JsonProperty("usuario_id")
    public Integer usuarioId;
    
    @JsonProperty("email")
    public String email;
    
    @JsonProperty("nombre")
    public String nombre;
    
    @JsonProperty("local_id")
    public Integer localId;
    
    @JsonProperty("es_god")
    public Boolean esGod;
    
    @JsonProperty("permisos")
    public Set<String> permisos;
    
    public LoginResponse() {}
    
    public LoginResponse(String accessToken, String refreshToken, Integer usuarioId, 
                        String email, String nombre, Integer localId, Boolean esGod,
                        Set<String> permisos) {
        this.accessToken = accessToken;
        this.refreshToken = refreshToken;
        this.usuarioId = usuarioId;
        this.email = email;
        this.nombre = nombre;
        this.localId = localId;
        this.esGod = esGod;
        this.permisos = permisos;
    }
}
