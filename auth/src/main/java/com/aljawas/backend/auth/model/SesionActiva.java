package com.aljawas.backend.auth.model;

import io.quarkus.hibernate.orm.panache.PanacheEntityBase;
import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "sesiones_activas")
public class SesionActiva extends PanacheEntityBase {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Integer id;

    @Column(name = "usuario_id", nullable = false)
    public Integer usuarioId;
    
    @Column(name = "dispositivo_id", nullable = false, unique = true)
    public String dispositivoId;
    
    @Column(name = "user_agent")
    public String userAgent;

    @Column(name = "ip_address")
    public String ipAddress;

    @Column(name = "navegador")
    public String navegador;

    @Column(name = "sistema_operativo")
    public String sistemaOperativo;
    
    @Column(name = "iniciado_en", nullable = false)
    public LocalDateTime iniciadoEn = LocalDateTime.now();

    @Column(name = "ultima_actividad_en")
    public LocalDateTime ultimaActividadEn = LocalDateTime.now();

    @Column(name = "terminado_en")
    public LocalDateTime terminadoEn;
    
    @Column(name = "ultimo_jwt_token", columnDefinition = "TEXT")
    public String ultimoJwtToken;

    @Column(name = "est_activa")
    public Boolean estActiva = true;
    
    public static SesionActiva findByDispositivo(String dispositivoId) {
        return find("dispositivoId = ?1", dispositivoId).firstResult();
    }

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
