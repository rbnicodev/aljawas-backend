package com.aljawas.backend.auth.model;

import io.quarkus.hibernate.orm.panache.PanacheEntityBase;
import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "oauth_tokens")
public class OAuthToken extends PanacheEntityBase {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Integer id;
    
    @Column(name = "usuario_id", nullable = false)
    public Integer usuarioId;
    
    @Column(name = "proveedor", nullable = false, length = 50)
    public String proveedor;  // google, facebook, apple
    
    @Column(name = "proveedor_usuario_id", nullable = false)
    public String proveedorUsuarioId;  // ID del usuario en el proveedor
    
    @Column(name = "access_token", nullable = false, columnDefinition = "TEXT")
    public String accessToken;
    
    @Column(name = "refresh_token", columnDefinition = "TEXT")
    public String refreshToken;
    
    @Column(name = "id_token", columnDefinition = "TEXT")
    public String idToken;
    
    @Column(name = "token_type", length = 50)
    public String tokenType = "Bearer";
    
    @Column(name = "expires_in")
    public Integer expiresIn;
    
    @Column(name = "scope", length = 500)
    public String scope;
    
    @Column(name = "email_proveedor")
    public String emailProveedor;
    
    @Column(name = "nombre_proveedor")
    public String nombreProveedor;
    
    @Column(name = "foto_url", length = 500)
    public String fotoUrl;
    
    @Column(name = "creado_en", nullable = false)
    public LocalDateTime creadoEn = LocalDateTime.now();
    
    @Column(name = "actualizado_en")
    public LocalDateTime actualizadoEn = LocalDateTime.now();
    
    @Column(name = "expira_en")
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
