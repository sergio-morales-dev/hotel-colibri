// ============================================================================
// DivisaController.java · Controlador REST para consultar monedas disponibles
// Qué es: Endpoint REST (URI fija del proyecto) que devuelve el catálogo de
//         monedas soportadas obteniéndolo del servicio SOAP de divisas.
// De qué depende: DivisasCliente (soap/DivisasCliente.java).
// ============================================================================
package com.example.api.controller;

import com.example.api.soap.DivisasCliente;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/divisas")
public class DivisaController {

    private final DivisasCliente divisasCliente;

    // Inyección por constructor siguiendo el estilo de los demás controllers.
    public DivisaController(DivisasCliente divisasCliente) {
        this.divisasCliente = divisasCliente;
    }

    // URI fija exigida por la especificación (prueba obligatoria 1).
    // Si el servicio SOAP está apagado, DivisasCliente lanza ServicioNoDisponibleException
    // y ManejadorErrores responde HTTP 503 en formato ProblemDetail sin trazas.
    @GetMapping
    public List<String> listarMonedas() {
        return divisasCliente.listarMonedas();
    }
}