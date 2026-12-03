package com.example.api.dto;

import jakarta.validation.constraints.NotBlank;

public record FacturaPeticion(
        @NotBlank(message = "El RFC es obligatorio")
        String rfc,

        @NotBlank(message = "La razón social es obligatoria")
        String razonSocial
) {
}