package com.aljawas.backend.auth.model;

import io.quarkus.hibernate.orm.panache.PanacheEntity;
import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "oauth_tokens")
public class OAuthToken extends PanacheEntity {
    
    @Column(nullable = false)
    public Integer usuarioId;
    
    @Column(nullable = false)
    public String proveedor;  // google, facebook, apple
    
    @Column(nullable = false, unique = true)
    public String proveedorUsuarioId;  // ID del usuario en el proveedor
    
    @Column(nullable = false, columnDefinition = "TEXT")
    public String accessToken;
    
    @Column(columnDefinition = "TEXT")
    public String refreshToken;
    
    @Column(columnDefinition = "TEXT")
    public String idToken;
    
    public String tokenType = "Bearer";
    public Integer expiresIn;
    public String scope;
    
    public String emailProveedor;
    public String nombreProveedor;
    public String fotoUrl;
    
    @Column(nullable = false)
    public LocalDateTime creadoEn = LocalDateTime.now();
    
    public LocalDateTime actualizadoEn = LocalDateTime.now();
    public LocalDateTime expiraEn;
    
    public static OAuthToken findByUsuarioAndProveedor(Integer usuarioId, String proveedor) {
        return find("usuarioId = ?1 AND proveedor = ?2", usuarioId, proveedor).firstResult();
    }
    
    public static OAuthToken findByProveedorUsuarioId(String proveedor, String proveedorUsuarioId) {
        return find("proveedor = ?1 AND proveedorUsuarioId = ?2", proveedor, proveedorUsuarioId).firstResult();
    }
    
    public boolean isExpired() {
        return expiraEn != null && LocalDateTime.now().isAfter(expiraEn);
    }
}
