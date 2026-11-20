package com.aljawas.backend.auth.model;

import io.quarkus.hibernate.orm.panache.PanacheEntity;
import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "sesiones_activas")
public class SesionActiva extends PanacheEntity {
    
    @Column(nullable = false)
    public Integer usuarioId;
    
    @Column(nullable = false, unique = true)
    public String dispositivoId;
    
    public String userAgent;
    public String ipAddress;
    public String navegador;
    public String sistemaOperativo;
    
    @Column(nullable = false)
    public LocalDateTime iniciadoEn = LocalDateTime.now();
    
    public LocalDateTime ultimaActividadEn = LocalDateTime.now();
    public LocalDateTime terminadoEn;
    
    @Column(columnDefinition = "TEXT")
    public String ultimoJwtToken;
    
    public Boolean estActiva = true;
    
    public static SesionActiva findByUsuarioAndDispositivo(Integer usuarioId, String dispositivoId) {
        return find("usuarioId = ?1 AND dispositivoId = ?2 AND estActiva = true", usuarioId, dispositivoId).firstResult();
    }
    
    public static void findAllActivasByUsuario(Integer usuarioId) {
        find("usuarioId = ?1 AND estActiva = true", usuarioId);
    }
    
    public void actualizarActividad() {
        this.ultimaActividadEn = LocalDateTime.now();
        this.persist();
    }
    
    public void terminarSesion() {
        this.estActiva = false;
        this.terminadoEn = LocalDateTime.now();
        this.persist();
    }
}
