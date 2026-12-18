package com.aljawas.backend.auth.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public class RestablecerContrasenaRequest {

    public String token;

    @JsonProperty("password_nueva")
    public String passwordNueva;

    public RestablecerContrasenaRequest() {}
}
