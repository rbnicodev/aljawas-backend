package com.aljawas.backend.auth.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public class CambiarContrasenaRequest {

    @JsonProperty("password_actual")
    public String passwordActual;

    @JsonProperty("password_nueva")
    public String passwordNueva;

    public CambiarContrasenaRequest() {}
}
