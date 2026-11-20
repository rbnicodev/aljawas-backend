package com.aljawas.backend.auth.model;

import io.quarkus.hibernate.orm.panache.PanacheEntity;
import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "refresh_tokens")
public class RefreshToken extends PanacheEntity {
    
    @Column(nullable = false)
    public Integer usuarioId;
    
    @Column(nullable = false, unique = true, columnDefinition = "TEXT")
    public String token;
    
    @Column(nullable = false)
    public String dispositivoId;  // unique identifier for device/browser
    
    public String userAgent;
    public String ipAddress;
    
    @Column(nullable = false)
    public LocalDateTime creadoEn = LocalDateTime.now();
    
    @Column(nullable = false)
    public LocalDateTime expiraEn;
    
    public LocalDateTime ultimoUsoEn;
    public Boolean estActivo = true;
    
    public static RefreshToken findByToken(String token) {
        return find("token = ?1 AND estActivo = true", token).firstResult();
    }
    
    public static RefreshToken findByUsuarioAndDispositivo(Integer usuarioId, String dispositivoId) {
        return find("usuarioId = ?1 AND dispositivoId = ?2 AND estActivo = true", usuarioId, dispositivoId).firstResult();
    }
    
    public boolean isExpired() {
        return LocalDateTime.now().isAfter(expiraEn);
    }
    
    public void revoke() {
        this.estActivo = false;
        this.persist();
    }
}
