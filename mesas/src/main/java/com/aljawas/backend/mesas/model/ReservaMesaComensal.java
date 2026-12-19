package com.aljawas.backend.mesas.model;

import jakarta.persistence.*;

@Entity
@Table(name = "reservas_mesa_comensales")
public class ReservaMesaComensal {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "reserva_id", nullable = false)
    private Integer reservaId;

    @Column(name = "orden", nullable = false)
    private Integer orden;

    @Column(name = "entrante_plato_id")
    private Integer entrantePlatoId;

    @Column(name = "principal_plato_id", nullable = false)
    private Integer principalPlatoId;

    @Column(name = "postre_plato_id")
    private Integer postrePlatoId;

    public ReservaMesaComensal() {}

    public ReservaMesaComensal(Integer reservaId, Integer orden, Integer entrantePlatoId, Integer principalPlatoId, Integer postrePlatoId) {
        this.reservaId = reservaId;
        this.orden = orden;
        this.entrantePlatoId = entrantePlatoId;
        this.principalPlatoId = principalPlatoId;
        this.postrePlatoId = postrePlatoId;
    }

    public Integer getId() { return id; }
    public Integer getReservaId() { return reservaId; }
    public Integer getOrden() { return orden; }
    public Integer getEntrantePlatoId() { return entrantePlatoId; }
    public Integer getPrincipalPlatoId() { return principalPlatoId; }
    public Integer getPostrePlatoId() { return postrePlatoId; }
}
