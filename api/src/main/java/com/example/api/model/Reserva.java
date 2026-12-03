package com.example.api.model;

import com.example.api.exception.ConflictoException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "reservas")
public class Reserva {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "habitacion_id", nullable = false)
    private Habitacion habitacion;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "huesped_id", nullable = false)
    private Huesped huesped;

    @Column(name = "fecha_entrada", nullable = false)
    private LocalDate fechaEntrada;

    @Column(name = "fecha_salida", nullable = false)
    private LocalDate fechaSalida;

    @Column(name = "num_huespedes", nullable = false)
    private Integer numHuespedes;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal total;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EstadoReserva estado = EstadoReserva.PENDIENTE;

    @Column(name = "folio_pago", length = 20)
    private String folioPago;

    @Column(name = "moneda_pago", length = 3)
    private String monedaPago;

    @Column(name = "monto_pagado", precision = 10, scale = 2)
    private BigDecimal montoPagado;

    @Column(name = "folio_factura", length = 20)
    private String folioFactura;

    protected Reserva() {
    }

    public Reserva(Habitacion habitacion, Huesped huesped, LocalDate fechaEntrada,
                   LocalDate fechaSalida, Integer numHuespedes, BigDecimal total) {
        this.habitacion = habitacion;
        this.huesped = huesped;
        this.fechaEntrada = fechaEntrada;
        this.fechaSalida = fechaSalida;
        this.numHuespedes = numHuespedes;
        this.total = total;
    }

    // ---------------- Transiciones del ciclo de vida ----------------

    public void confirmarPago(String folioPago, String monedaPago, BigDecimal montoPagado) {
        if (this.estado != EstadoReserva.PENDIENTE) {
            throw new ConflictoException("Solo se pueden pagar reservas en estado PENDIENTE (estado actual: "
                    + this.estado + ")");
        }
        this.folioPago = folioPago;
        this.monedaPago = monedaPago;
        this.montoPagado = montoPagado;
        this.estado = EstadoReserva.CONFIRMADA;
    }

    public void registrarFactura(String folioFactura) {
        if (this.folioPago == null || this.estado == EstadoReserva.PENDIENTE
                || this.estado == EstadoReserva.CANCELADA) {
            throw new ConflictoException("La reserva no tiene un pago válido para facturar");
        }
        if (this.folioFactura != null) {
            throw new ConflictoException("La reserva ya cuenta con la factura " + this.folioFactura);
        }
        this.folioFactura = folioFactura;
    }

    public void cancelar() {
        if (this.estado != EstadoReserva.PENDIENTE && this.estado != EstadoReserva.CONFIRMADA) {
            throw new ConflictoException("No se puede cancelar una reserva en estado " + this.estado);
        }
        this.estado = EstadoReserva.CANCELADA;
    }

    public void registrarLlegada() {
        if (this.estado != EstadoReserva.CONFIRMADA) {
            throw new ConflictoException("Solo se puede registrar llegada en reservas CONFIRMADA (estado actual: "
                    + this.estado + ")");
        }
        this.estado = EstadoReserva.EN_CURSO;
    }

    public void registrarSalida() {
        if (this.estado != EstadoReserva.EN_CURSO) {
            throw new ConflictoException("Solo se puede registrar salida en reservas EN_CURSO (estado actual: "
                    + this.estado + ")");
        }
        this.estado = EstadoReserva.FINALIZADA;
    }

    // ---------------- Getters ----------------

    public Long getId() {
        return id;
    }

    public Habitacion getHabitacion() {
        return habitacion;
    }

    public Huesped getHuesped() {
        return huesped;
    }

    public LocalDate getFechaEntrada() {
        return fechaEntrada;
    }

    public LocalDate getFechaSalida() {
        return fechaSalida;
    }

    public Integer getNumHuespedes() {
        return numHuespedes;
    }

    public BigDecimal getTotal() {
        return total;
    }

    public EstadoReserva getEstado() {
        return estado;
    }

    public String getFolioPago() {
        return folioPago;
    }

    public String getMonedaPago() {
        return monedaPago;
    }

    public BigDecimal getMontoPagado() {
        return montoPagado;
    }

    public String getFolioFactura() {
        return folioFactura;
    }
}