package com.aljawas.backend.auth.model;

import io.quarkus.hibernate.orm.panache.PanacheEntityBase;
import jakarta.persistence.*;
import java.time.LocalDateTime;

/** Cuenta de un proveedor (Google, Facebook, Apple) vinculada a un usuario. No se guardan los tokens del proveedor. */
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
    
    public static OAuthToken findByUsuarioAndProveedor(Integer usuarioId, String proveedor) {
        return find("usuarioId = ?1 AND proveedor = ?2", usuarioId, proveedor).firstResult();
    }
    
    public static OAuthToken findByProveedorUsuarioId(String proveedor, String proveedorUsuarioId) {
        return find("proveedor = ?1 AND proveedorUsuarioId = ?2", proveedor, proveedorUsuarioId).firstResult();
    }
}
