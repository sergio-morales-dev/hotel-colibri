package com.example.api.dto;

import com.example.api.model.Reserva;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;
import java.util.Locale;

public record FacturaRespuesta(
        @JsonProperty("@context") String contexto,
        @JsonProperty("@type") String tipoSchema,
        String identifier,
        String referencesOrder,
        String paymentId,
        ClienteFactura customer,
        BigDecimal totalPaymentDue,
        String priceCurrency
) {

    public record ClienteFactura(
            @JsonProperty("@type") String tipoSchema,
            String taxID,
            String name
    ) {
    }

    public static FacturaRespuesta desde(Reserva r, String rfc, String razonSocial) {
        return new FacturaRespuesta(
                "https://schema.org",
                "Invoice",
                r.getFolioFactura(),
                ReservaRespuesta.PREFIJO_FOLIO + r.getId(),
                r.getFolioPago(),
                new ClienteFactura("Organization", rfc.trim().toUpperCase(Locale.ROOT), razonSocial.trim()),
                r.getMontoPagado(),
                r.getMonedaPago()
        );
    }
}