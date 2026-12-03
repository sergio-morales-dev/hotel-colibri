// ============================================================================
// CotizacionController.java · Controlador REST para cotizar reservas
// Qué es: Endpoint REST (URI fija del proyecto) que consulta el total en MXN
//         de una reserva en MySQL y lo convierte a otra moneda vía SOAP.
// De qué depende: ReservaService (service/ReservaService.java),
//                 DivisasCliente (soap/DivisasCliente.java) y
//                 CotizacionRespuesta (dto/CotizacionRespuesta.java).
// ============================================================================
package com.example.api.controller;

import com.example.api.dto.CotizacionRespuesta;
import com.example.api.model.Reserva;
import com.example.api.service.ReservaService;
import com.example.api.soap.DivisasCliente;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;

@RestController
@RequestMapping("/api/v1/reservas")
public class CotizacionController {

    private final ReservaService reservaService;
    private final DivisasCliente divisasCliente;

    // Inyección por constructor de las dos dependencias que se componen aquí:
    // el servicio local de reservas (MySQL) y el cliente SOAP de divisas.
    public CotizacionController(ReservaService reservaService, DivisasCliente divisasCliente) {
        this.reservaService = reservaService;
        this.divisasCliente = divisasCliente;
    }

    // URI fija exigida por la especificación (pruebas obligatorias 6, 7 y 18).
    // Primero validamos que la reserva exista (404 si no existe) y luego
    // delegamos la conversión al servicio SOAP sin validar monedas localmente.
    @GetMapping("/{id}/cotizacion")
    public CotizacionRespuesta cotizarReserva(
            @PathVariable Long id,
            @RequestParam String moneda
    ) {
        Reserva reserva = reservaService.buscarPorId(id);
        BigDecimal totalMxn = reserva.getTotal();
        BigDecimal montoConvertido = divisasCliente.convertir(totalMxn, "MXN", moneda);

        return CotizacionRespuesta.desde(reserva.getId(), totalMxn, montoConvertido, moneda);
    }
}