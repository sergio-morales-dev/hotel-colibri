package com.example.api.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import org.springframework.context.annotation.Configuration;

@Configuration
@OpenAPIDefinition(
        info = @Info(
                title = "API REST · Hotel Colibrí",
                version = "1.0.0",
                description = "Fachada REST para habitaciones, huéspedes, reservas, cotización en divisas, pagos y facturación."
        )
)
public class OpenApiConfig {
}