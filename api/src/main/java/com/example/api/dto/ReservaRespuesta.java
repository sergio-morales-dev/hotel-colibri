package com.example.api.dto;

import com.example.api.model.Habitacion;
import com.example.api.model.Huesped;
import com.example.api.model.Reserva;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ReservaRespuesta(
        @JsonProperty("@context") String contexto,
        @JsonProperty("@type") String tipoSchema,
        String reservationId,
        String reservationStatus,
        LocalDate checkinTime,
        LocalDate checkoutTime,
        Integer numAdults,
        Persona underName,
        Cuarto reservationFor,
        BigDecimal totalPrice,
        String priceCurrency,
        String estadoHotel,
        String folioPago,
        String folioFactura
) {

    public static final String PREFIJO_FOLIO = "RES-";

    public record Persona(
            @JsonProperty("@type") String tipoSchema,
            String identifier,
            String name,
            String email) {
    }

    public record Cuarto(
            @JsonProperty("@type") String tipoSchema,
            String identifier,
            String name) {
    }

    public static ReservaRespuesta desde(Reserva r) {
        Huesped h = r.getHuesped();
        Habitacion hab = r.getHabitacion();
        return new ReservaRespuesta(
                "https://schema.org",
                "LodgingReservation",
                PREFIJO_FOLIO + r.getId(),
                r.getEstado().getEstadoSchema(),
                r.getFechaEntrada(),
                r.getFechaSalida(),
                r.getNumHuespedes(),
                new Persona("Person", String.valueOf(h.getId()), h.getNombre(), h.getEmail()),
                new Cuarto("HotelRoom", hab.getNumero(), "Habitación " + hab.getNumero() + " · " + hab.getTipo()),
                r.getTotal(),
                HabitacionRespuesta.MONEDA_BASE,
                r.getEstado().name(),
                r.getFolioPago(),
                r.getFolioFactura()
        );
    }
}