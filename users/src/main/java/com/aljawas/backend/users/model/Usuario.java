package com.aljawas.backend.users.model;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "usuarios")
public class Usuario {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;
    
    @Column(name = "nombre", nullable = false)
    private String nombre;
    
    @Column(name = "email", nullable = false, unique = true)
    private String email;
    
    @Column(name = "foto_url", length = 500)
    private String fotoUrl;

    @Column(name = "contrasena_hash")
    private String contrasenaHash;

    @Column(name = "requiere_cambio_contraseña")
    private Boolean requiereCambioContrasena = false;
    
    @Column(name = "local_id", nullable = false)
    private Integer localId;
    
    @Column(name = "perfil_id")
    private Integer perfilId;

    @Column(name = "es_god", nullable = false)
    private Boolean esGod = false;
    
    @Column(name = "activo", nullable = false)
    private Boolean activo = true;
    
    /** Bloqueo manual del administrador; no caduca. */
    @Column(name = "bloqueado")
    private Boolean bloqueado = false;

    /** Bloqueo temporal por intentos fallidos de login (lo gestiona el módulo auth). */
    @Column(name = "bloqueado_hasta")
    private LocalDateTime bloqueadoHasta;

    @Column(name = "intentos_fallidos_login")
    private Integer intentosFallidosLogin = 0;

    @Column(name = "fecha_creacion", nullable = false, updatable = false)
    private LocalDateTime fechaCreacion;
    
    @Column(name = "fecha_actualizacion")
    private LocalDateTime fechaActualizacion;
    
    // ===== Datos del libro de socios =====

    @Column(name = "numero_socio")
    private Integer numeroSocio;

    @Column(name = "telefono", length = 30)
    private String telefono;

    @Column(name = "dni", length = 20)
    private String dni;

    @Column(name = "direccion")
    private String direccion;

    @Column(name = "codigo_postal", length = 10)
    private String codigoPostal;

    @Column(name = "localidad", length = 100)
    private String localidad;

    @Column(name = "provincia", length = 100)
    private String provincia;

    @Column(name = "fecha_nacimiento")
    private LocalDate fechaNacimiento;

    @Column(name = "fecha_alta")
    private LocalDate fechaAlta;

    @Column(name = "fecha_baja")
    private LocalDate fechaBaja;

    @Column(name = "ultimo_acceso", insertable = false, updatable = false)
    private LocalDateTime ultimoAcceso;

    public Integer getNumeroSocio() { return numeroSocio; }
    public void setNumeroSocio(Integer numeroSocio) { this.numeroSocio = numeroSocio; }
    public String getTelefono() { return telefono; }
    public void setTelefono(String telefono) { this.telefono = telefono; }
    public String getDni() { return dni; }
    public void setDni(String dni) { this.dni = dni; }
    public String getDireccion() { return direccion; }
    public void setDireccion(String direccion) { this.direccion = direccion; }
    public String getCodigoPostal() { return codigoPostal; }
    public void setCodigoPostal(String codigoPostal) { this.codigoPostal = codigoPostal; }
    public String getLocalidad() { return localidad; }
    public void setLocalidad(String localidad) { this.localidad = localidad; }
    public String getProvincia() { return provincia; }
    public void setProvincia(String provincia) { this.provincia = provincia; }
    public LocalDate getFechaNacimiento() { return fechaNacimiento; }
    public void setFechaNacimiento(LocalDate fechaNacimiento) { this.fechaNacimiento = fechaNacimiento; }
    public LocalDate getFechaAlta() { return fechaAlta; }
    public void setFechaAlta(LocalDate fechaAlta) { this.fechaAlta = fechaAlta; }
    public LocalDate getFechaBaja() { return fechaBaja; }
    public void setFechaBaja(LocalDate fechaBaja) { this.fechaBaja = fechaBaja; }
    public LocalDateTime getUltimoAcceso() { return ultimoAcceso; }

    @PrePersist
    protected void onCreate() {
        if (fechaAlta == null && localId != null) {
            fechaAlta = LocalDate.now();
        }
        fechaCreacion = LocalDateTime.now();
        fechaActualizacion = LocalDateTime.now();
    }
    
    @PreUpdate
    protected void onUpdate() {
        fechaActualizacion = LocalDateTime.now();
    }
    
    // Constructors
    public Usuario() {}
    
    public Usuario(String nombre, String email, Integer localId) {
        this.nombre = nombre;
        this.email = email;
        this.localId = localId;
        this.esGod = false;
        this.activo = true;
    }
    
    // Getters and Setters
    public Integer getId() {
        return id;
    }
    
    public void setId(Integer id) {
        this.id = id;
    }
    
    public String getNombre() {
        return nombre;
    }
    
    public void setNombre(String nombre) {
        this.nombre = nombre;
    }
    
    public String getEmail() {
        return email;
    }
    
    public void setEmail(String email) {
        this.email = email;
    }
    
    public String getFotoUrl() {
        return fotoUrl;
    }
    
    public void setFotoUrl(String fotoUrl) {
        this.fotoUrl = fotoUrl;
    }
    
    public String getContrasenaHash() {
        return contrasenaHash;
    }

    public void setContrasenaHash(String contrasenaHash) {
        this.contrasenaHash = contrasenaHash;
    }

    public Boolean getRequiereCambioContrasena() {
        return requiereCambioContrasena;
    }

    public void setRequiereCambioContrasena(Boolean requiereCambioContrasena) {
        this.requiereCambioContrasena = requiereCambioContrasena;
    }

    public Integer getLocalId() {
        return localId;
    }
    
    public void setLocalId(Integer localId) {
        this.localId = localId;
    }
    
    public Integer getPerfilId() {
        return perfilId;
    }

    public void setPerfilId(Integer perfilId) {
        this.perfilId = perfilId;
    }

    public Boolean getEsGod() {
        return esGod;
    }
    
    public void setEsGod(Boolean esGod) {
        this.esGod = esGod;
    }
    
    public Boolean getActivo() {
        return activo;
    }
    
    public void setActivo(Boolean activo) {
        this.activo = activo;
    }
    
    public Boolean getBloqueado() {
        return bloqueado;
    }

    public void setBloqueado(Boolean bloqueado) {
        this.bloqueado = bloqueado;
    }

    public LocalDateTime getBloqueadoHasta() {
        return bloqueadoHasta;
    }

    /** Levanta el bloqueo manual y el temporal, y reinicia el contador de intentos fallidos. */
    public void desbloquear() {
        this.bloqueado = false;
        this.bloqueadoHasta = null;
        this.intentosFallidosLogin = 0;
    }

    public LocalDateTime getFechaCreacion() {
        return fechaCreacion;
    }
    
    public void setFechaCreacion(LocalDateTime fechaCreacion) {
        this.fechaCreacion = fechaCreacion;
    }
    
    public LocalDateTime getFechaActualizacion() {
        return fechaActualizacion;
    }
    
    public void setFechaActualizacion(LocalDateTime fechaActualizacion) {
        this.fechaActualizacion = fechaActualizacion;
    }
    
    @Override
    public String toString() {
        return "Usuario{" +
                "id=" + id +
                ", nombre='" + nombre + '\'' +
                ", email='" + email + '\'' +
                ", localId=" + localId +
                ", esGod=" + esGod +
                ", activo=" + activo +
                '}';
    }
}
