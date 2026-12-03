// ============================================================================
// CotizacionRespuesta.java · DTO JSON-LD para cotización de reservas
// Qué es: Record inmutable que representa el precio convertido de una reserva
//         usando el tipo PriceSpecification del vocabulario schema.org.
// De qué depende: com.fasterxml.jackson.annotation.JsonProperty y java.math.BigDecimal.
// ============================================================================
package com.example.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;

public record CotizacionRespuesta(
        // @JsonProperty permite generar las claves "@context" y "@type" con arroba,
        // ya que en Java los nombres de atributo no pueden empezar con '@'.
        @JsonProperty("@context") String context,
        @JsonProperty("@type") String type,
        BigDecimal price,
        String priceCurrency,
        String description
) {

    private static final String CONTEXTO_SCHEMA = "https://schema.org";
    private static final String TIPO_PRECIO = "PriceSpecification";

    // Método de fábrica estático (mismo patrón que HabitacionRespuesta y ReservaRespuesta)
    // para construir la respuesta semántica desde el controller sin repetir texto.
    public static CotizacionRespuesta desde(
            Long reservaId,
            BigDecimal totalMxn,
            BigDecimal montoConvertido,
            String monedaDestino
    ) {
        String monedaNormalizada = monedaDestino.trim().toUpperCase(Locale.ROOT);
        BigDecimal totalOriginalFormateado = totalMxn.setScale(2, RoundingMode.HALF_UP);
        BigDecimal precioFinalFormateado = montoConvertido.setScale(2, RoundingMode.HALF_UP);

        String descripcion = "Cotización de la reserva RES-" + reservaId
                + ": " + totalOriginalFormateado + " MXN";

        return new CotizacionRespuesta(
                CONTEXTO_SCHEMA,
                TIPO_PRECIO,
                precioFinalFormateado,
                monedaNormalizada,
                descripcion
        );
    }
}