package com.aljawas.backend.payments.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Apunte del libro de tesorería. Según su tipo mueve dinero de una cuenta, suma al resultado (categoría) y/o
 * cambia lo que debe un socio. No se edita ni se borra: se anula.
 */
@Entity
@Table(name = "movimientos")
public class Movimiento {

    public enum Tipo {
        /** Entra dinero en una cuenta (donación, venta de lotería...). */
        INGRESO,
        /** Sale dinero de una cuenta para un gasto. */
        GASTO,
        /** Dinero que pasa de una cuenta a otra. */
        TRASPASO,
        /** Lo que debe un socio: cuota, aportación, menú. */
        CARGO,
        /** Lo contrario de un cargo: rebaja lo que debe el socio y resta ingreso (sobrante, descuento, error). */
        ABONO,
        /** El socio paga: entra dinero y baja su deuda. */
        COBRO,
        /** Gasto que adelantó un socio: la asociación se lo debe. */
        GASTO_SOCIO,
        /** Se devuelve dinero a un socio. */
        PAGO_SOCIO
    }

    public enum Estado { PENDIENTE, CONFIRMADO, RECHAZADO }

    public static final String ORIGEN_CUOTA = "CUOTA";
    public static final String ORIGEN_MENU = "MENU_MESA";
    public static final String ORIGEN_INVENTARIO = "INVENTARIO";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "local_id", nullable = false)
    private Integer localId;

    @Column(nullable = false, length = 20)
    private String tipo;

    @Column(nullable = false, length = 20)
    private String estado = Estado.CONFIRMADO.name();

    @Column(nullable = false)
    private LocalDate fecha;

    @Column(nullable = false)
    private String concepto;

    @Column(columnDefinition = "TEXT")
    private String notas;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal importe;

    @Column(name = "categoria_id")
    private Integer categoriaId;

    @Column(name = "cuenta_id")
    private Integer cuentaId;

    @Column(name = "cuenta_destino_id")
    private Integer cuentaDestinoId;

    @Column(name = "usuario_id")
    private Integer usuarioId;

    @Column(length = 20)
    private String origen;

    @Column(name = "origen_ref", length = 50)
    private String origenRef;

    @Column(length = 36)
    private String lote;

    @Column(name = "adjunto_id")
    private Integer adjuntoId;

    @Column(name = "registrado_por")
    private Integer registradoPor;

    @Column(name = "fecha_registro", nullable = false, updatable = false)
    private LocalDateTime fechaRegistro;

    @Column(name = "revisado_por")
    private Integer revisadoPor;

    @Column(name = "fecha_revision")
    private LocalDateTime fechaRevision;

    @Column(name = "motivo_rechazo")
    private String motivoRechazo;

    @Column(nullable = false)
    private Boolean anulado = false;

    @Column(name = "anulado_por")
    private Integer anuladoPor;

    @Column(name = "fecha_anulacion")
    private LocalDateTime fechaAnulacion;

    @Column(name = "motivo_anulacion")
    private String motivoAnulacion;

    @PrePersist
    void alCrear() {
        fechaRegistro = LocalDateTime.now();
    }

    public Tipo tipo() { return Tipo.valueOf(tipo); }
    public Estado estado() { return Estado.valueOf(estado); }

    public void anular(Integer usuarioId, String motivo) {
        anulado = true;
        anuladoPor = usuarioId;
        fechaAnulacion = LocalDateTime.now();
        motivoAnulacion = motivo;
    }

    public void revisar(Integer usuarioId, Estado nuevo, String motivo) {
        estado = nuevo.name();
        revisadoPor = usuarioId;
        fechaRevision = LocalDateTime.now();
        motivoRechazo = motivo;
    }

    public Integer getId() { return id; }
    public Integer getLocalId() { return localId; }
    public void setLocalId(Integer localId) { this.localId = localId; }
    public String getTipo() { return tipo; }
    public void setTipo(Tipo tipo) { this.tipo = tipo.name(); }
    public String getEstado() { return estado; }
    public void setEstado(Estado estado) { this.estado = estado.name(); }
    public LocalDate getFecha() { return fecha; }
    public void setFecha(LocalDate fecha) { this.fecha = fecha; }
    public String getConcepto() { return concepto; }
    public void setConcepto(String concepto) { this.concepto = concepto; }
    public String getNotas() { return notas; }
    public void setNotas(String notas) { this.notas = notas; }
    public BigDecimal getImporte() { return importe; }
    public void setImporte(BigDecimal importe) { this.importe = importe; }
    public Integer getCategoriaId() { return categoriaId; }
    public void setCategoriaId(Integer categoriaId) { this.categoriaId = categoriaId; }
    public Integer getCuentaId() { return cuentaId; }
    public void setCuentaId(Integer cuentaId) { this.cuentaId = cuentaId; }
    public Integer getCuentaDestinoId() { return cuentaDestinoId; }
    public void setCuentaDestinoId(Integer cuentaDestinoId) { this.cuentaDestinoId = cuentaDestinoId; }
    public Integer getUsuarioId() { return usuarioId; }
    public void setUsuarioId(Integer usuarioId) { this.usuarioId = usuarioId; }
    public String getOrigen() { return origen; }
    public void setOrigen(String origen) { this.origen = origen; }
    public String getOrigenRef() { return origenRef; }
    public void setOrigenRef(String origenRef) { this.origenRef = origenRef; }
    public String getLote() { return lote; }
    public void setLote(String lote) { this.lote = lote; }
    public Integer getAdjuntoId() { return adjuntoId; }
    public void setAdjuntoId(Integer adjuntoId) { this.adjuntoId = adjuntoId; }
    public Integer getRegistradoPor() { return registradoPor; }
    public void setRegistradoPor(Integer registradoPor) { this.registradoPor = registradoPor; }
    public LocalDateTime getFechaRegistro() { return fechaRegistro; }
    public Integer getRevisadoPor() { return revisadoPor; }
    public LocalDateTime getFechaRevision() { return fechaRevision; }
    public String getMotivoRechazo() { return motivoRechazo; }
    public Boolean getAnulado() { return anulado; }
    public Integer getAnuladoPor() { return anuladoPor; }
    public LocalDateTime getFechaAnulacion() { return fechaAnulacion; }
    public String getMotivoAnulacion() { return motivoAnulacion; }
}
