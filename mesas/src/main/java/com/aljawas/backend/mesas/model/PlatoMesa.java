package com.aljawas.backend.mesas.model;

import jakarta.persistence.*;

import java.util.List;

/**
 * Plato ofertado en el menú de un turno. El precio no va en el plato: el menú se cobra por adulto y por niño.
 */
@Entity
@Table(name = "platos_mesa")
public class PlatoMesa {

    public static final List<String> TIPOS = List.of("entrante", "principal", "postre");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "menu_id", nullable = false)
    private Integer menuId;

    @Column(name = "tipo", nullable = false)
    private String tipo;

    @Column(name = "nombre", nullable = false)
    private String nombre;

    @Column(name = "descripcion")
    private String descripcion;

    @Column(name = "disponible", nullable = false)
    private Boolean disponible = true;

    public PlatoMesa() {}

    public PlatoMesa(Integer menuId, String tipo, String nombre, String descripcion) {
        this.menuId = menuId;
        this.tipo = tipo;
        this.nombre = nombre;
        this.descripcion = descripcion;
    }

    public Integer getId() { return id; }
    public Integer getMenuId() { return menuId; }
    public String getTipo() { return tipo; }
    public String getNombre() { return nombre; }
    public String getDescripcion() { return descripcion; }
    public Boolean getDisponible() { return disponible; }
    public void setDisponible(Boolean disponible) { this.disponible = disponible; }
    public void setTipo(String tipo) { this.tipo = tipo; }
    public void setNombre(String nombre) { this.nombre = nombre; }
    public void setDescripcion(String descripcion) { this.descripcion = descripcion; }
}
