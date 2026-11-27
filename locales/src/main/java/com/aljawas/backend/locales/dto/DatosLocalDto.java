package com.aljawas.backend.locales.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Campos editables de un local. El código no es editable tras la creación.
 */
public class DatosLocalDto {

    @NotBlank(message = "nombre es obligatorio")
    @Size(max = 255, message = "nombre no puede superar 255 caracteres")
    private String nombre;

    private String descripcion;
    private String direccion;
    private String ciudad;
    private String provincia;

    @Size(max = 10, message = "codigo_postal no puede superar 10 caracteres")
    private String codigoPostal;

    @Size(max = 20, message = "telefono no puede superar 20 caracteres")
    private String telefono;

    @Size(max = 255, message = "email no puede superar 255 caracteres")
    private String email;

    @Size(max = 255, message = "website no puede superar 255 caracteres")
    private String website;

    @Size(max = 500, message = "imagen_url no puede superar 500 caracteres")
    private String imagenUrl;

    @Size(max = 50, message = "zona_horaria no puede superar 50 caracteres")
    private String zonaHoraria;

    @Size(max = 10, message = "idioma_por_defecto no puede superar 10 caracteres")
    private String idiomaPorDefecto;

    @Size(min = 3, max = 3, message = "moneda debe tener 3 caracteres")
    private String moneda;

    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }
    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) { this.descripcion = descripcion; }
    public String getDireccion() { return direccion; }
    public void setDireccion(String direccion) { this.direccion = direccion; }
    public String getCiudad() { return ciudad; }
    public void setCiudad(String ciudad) { this.ciudad = ciudad; }
    public String getProvincia() { return provincia; }
    public void setProvincia(String provincia) { this.provincia = provincia; }
    public String getCodigoPostal() { return codigoPostal; }
    public void setCodigoPostal(String codigoPostal) { this.codigoPostal = codigoPostal; }
    public String getTelefono() { return telefono; }
    public void setTelefono(String telefono) { this.telefono = telefono; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getWebsite() { return website; }
    public void setWebsite(String website) { this.website = website; }
    public String getImagenUrl() { return imagenUrl; }
    public void setImagenUrl(String imagenUrl) { this.imagenUrl = imagenUrl; }
    public String getZonaHoraria() { return zonaHoraria; }
    public void setZonaHoraria(String zonaHoraria) { this.zonaHoraria = zonaHoraria; }
    public String getIdiomaPorDefecto() { return idiomaPorDefecto; }
    public void setIdiomaPorDefecto(String idiomaPorDefecto) { this.idiomaPorDefecto = idiomaPorDefecto; }
    public String getMoneda() { return moneda; }
    public void setMoneda(String moneda) { this.moneda = moneda; }
}
