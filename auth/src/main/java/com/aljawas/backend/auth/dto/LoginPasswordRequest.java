package com.aljawas.backend.auth.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public class LoginPasswordRequest {

    @JsonProperty("email")
    public String email;

    @JsonProperty("password")
    public String password;

    @JsonProperty("dispositivo_id")
    public String dispositivoId;

    public LoginPasswordRequest() {}
}
