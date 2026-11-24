package com.aljawas.backend.auth.model;

import io.quarkus.hibernate.orm.panache.PanacheEntityBase;
import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "refresh_tokens")
public class RefreshToken extends PanacheEntityBase {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Integer id;

    @Column(name = "usuario_id", nullable = false)
    public Integer usuarioId;
    
    @Column(name = "token", nullable = false, unique = true, columnDefinition = "TEXT")
    public String token;
    
    @Column(name = "dispositivo_id", nullable = false)
    public String dispositivoId;  // unique identifier for device/browser
    
    @Column(name = "user_agent")
    public String userAgent;

    @Column(name = "ip_address")
    public String ipAddress;
    
    @Column(name = "creado_en", nullable = false)
    public LocalDateTime creadoEn = LocalDateTime.now();
    
    @Column(name = "expira_en", nullable = false)
    public LocalDateTime expiraEn;

    @Column(name = "ultimo_uso_en")
    public LocalDateTime ultimoUsoEn;

    @Column(name = "est_activo")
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
