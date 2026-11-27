package com.aljawas.backend.locales.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class CreateLocalDto extends DatosLocalDto {

    @NotBlank(message = "codigo es obligatorio")
    @Size(max = 50, message = "codigo no puede superar 50 caracteres")
    private String codigo;

    public String getCodigo() { return codigo; }
    public void setCodigo(String codigo) { this.codigo = codigo; }
}
