package com.aljawas.backend.adjuntos.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/** Metadatos de un archivo subido; el contenido está en disco, en {@code ruta}. */
@Entity
@Table(name = "adjuntos")
public class Adjunto {

    /** TESORERIA: justificantes (privados). TABLON: imágenes que ve todo el local. */
    public enum Ambito { TESORERIA, TABLON }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "local_id", nullable = false)
    private Integer localId;

    @Column(nullable = false, length = 20)
    private String ambito;

    @Column(nullable = false)
    private String nombre;

    @Column(name = "tipo_mime", nullable = false, length = 100)
    private String tipoMime;

    @Column(nullable = false)
    private Integer tamano;

    @Column(nullable = false, length = 500)
    private String ruta;

    @Column(name = "subido_por")
    private Integer subidoPor;

    @Column(name = "fecha_creacion", nullable = false, updatable = false)
    private LocalDateTime fechaCreacion;

    @PrePersist
    void alCrear() {
        fechaCreacion = LocalDateTime.now();
    }

    public Ambito ambito() { return Ambito.valueOf(ambito); }

    public Integer getId() { return id; }
    public Integer getLocalId() { return localId; }
    public void setLocalId(Integer localId) { this.localId = localId; }
    public String getAmbito() { return ambito; }
    public void setAmbito(Ambito ambito) { this.ambito = ambito.name(); }
    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }
    public String getTipoMime() { return tipoMime; }
    public void setTipoMime(String tipoMime) { this.tipoMime = tipoMime; }
    public Integer getTamano() { return tamano; }
    public void setTamano(Integer tamano) { this.tamano = tamano; }
    public String getRuta() { return ruta; }
    public void setRuta(String ruta) { this.ruta = ruta; }
    public Integer getSubidoPor() { return subidoPor; }
    public void setSubidoPor(Integer subidoPor) { this.subidoPor = subidoPor; }
    public LocalDateTime getFechaCreacion() { return fechaCreacion; }
}
