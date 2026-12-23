package com.aljawas.backend.locales.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class CreateLocalDto extends DatosLocalDto {

    @NotBlank(message = "codigo es obligatorio")
    @Size(max = 50, message = "codigo no puede superar 50 caracteres")
    private String codigo;

    /** Opcional: quien administrará el local. Sin él, el local nace sin nadie que pueda entrar. */
    @Valid
    private AdministradorDto administrador;

    public AdministradorDto getAdministrador() { return administrador; }
    public void setAdministrador(AdministradorDto administrador) { this.administrador = administrador; }
    public String getCodigo() { return codigo; }
    public void setCodigo(String codigo) { this.codigo = codigo; }
}
