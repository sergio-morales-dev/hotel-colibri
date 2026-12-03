package com.example.api.controller;

import com.example.api.dto.FacturaPeticion;
import com.example.api.dto.FacturaRespuesta;
import com.example.api.dto.PagoPeticion;
import com.example.api.dto.ReservaPeticion;
import com.example.api.dto.ReservaRespuesta;
import com.example.api.model.EstadoReserva;
import com.example.api.service.ReservaService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/v1/reservas")
public class ReservaController {

    private final ReservaService reservaService;

    public ReservaController(ReservaService reservaService) {
        this.reservaService = reservaService;
    }

    @PostMapping
    public ResponseEntity<ReservaRespuesta> crear(@Valid @RequestBody ReservaPeticion peticion) {
        ReservaRespuesta creada = reservaService.crear(peticion);
        String id = creada.reservationId().substring(ReservaRespuesta.PREFIJO_FOLIO.length());
        URI ubicacion = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(id)
                .toUri();
        return ResponseEntity.created(ubicacion).body(creada);
    }

    @GetMapping
    public List<ReservaRespuesta> listar(
            @RequestParam(required = false) EstadoReserva estado,
            @RequestParam(required = false) Long huesped
    ) {
        return reservaService.listar(estado, huesped);
    }

    @GetMapping("/{id}")
    public ReservaRespuesta obtener(@PathVariable Long id) {
        return reservaService.obtener(id);
    }

    @PostMapping("/{id}/pago")
    public ReservaRespuesta pagar(
            @PathVariable Long id,
            @Valid @RequestBody PagoPeticion peticion
    ) {
        return reservaService.pagar(id, peticion);
    }

    @PostMapping("/{id}/factura")
    public ResponseEntity<FacturaRespuesta> facturar(
            @PathVariable Long id,
            @Valid @RequestBody FacturaPeticion peticion
    ) {
        FacturaRespuesta factura = reservaService.facturar(id, peticion);
        return ResponseEntity.status(HttpStatus.CREATED).body(factura);
    }

    @PostMapping("/{id}/cancelacion")
    public ReservaRespuesta cancelar(@PathVariable Long id) {
        return reservaService.cancelar(id);
    }

    @PostMapping("/{id}/llegada")
    public ReservaRespuesta registrarLlegada(@PathVariable Long id) {
        return reservaService.registrarLlegada(id);
    }

    @PostMapping("/{id}/salida")
    public ReservaRespuesta registrarSalida(@PathVariable Long id) {
        return reservaService.registrarSalida(id);
    }
}