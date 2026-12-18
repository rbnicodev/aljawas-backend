package com.aljawas.backend.auth.model;

import io.quarkus.hibernate.orm.panache.PanacheEntityBase;
import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "tokens_contrasena")
public class TokenContrasena extends PanacheEntityBase {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Integer id;

    @Column(name = "usuario_id", nullable = false)
    public Integer usuarioId;

    @Column(name = "token_hash", nullable = false, unique = true, length = 64)
    public String tokenHash;

    @Column(name = "expira_en", nullable = false)
    public LocalDateTime expiraEn;

    @Column(name = "usado_en")
    public LocalDateTime usadoEn;

    @Column(name = "creado_en", nullable = false)
    public LocalDateTime creadoEn = LocalDateTime.now();

    public static TokenContrasena buscarPorHash(String tokenHash) {
        return find("tokenHash", tokenHash).firstResult();
    }
}
