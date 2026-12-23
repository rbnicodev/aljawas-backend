package com.aljawas.backend.shared.ajustes;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * Valor que el god ha cambiado respecto al de fábrica. La clave es la de un {@link Ajuste} o la de un parámetro de
 * local, y entonces es el valor con el que nacen los locales nuevos.
 */
@Entity
@Table(name = "ajustes_plataforma")
public class AjustePlataforma {

    @Id
    @Column(name = "clave", length = 100)
    public String clave;

    @Column(name = "valor", nullable = false, columnDefinition = "TEXT")
    public String valor;

    @Column(name = "actualizado_en", nullable = false)
    public LocalDateTime actualizadoEn;
}
