package com.example.api.service;

import com.example.api.dto.FacturaPeticion;
import com.example.api.dto.FacturaRespuesta;
import com.example.api.dto.PagoPeticion;
import com.example.api.dto.ReservaPeticion;
import com.example.api.dto.ReservaRespuesta;
import com.example.api.exception.ConflictoException;
import com.example.api.exception.RecursoNoEncontradoException;
import com.example.api.exception.ReglaNegocioException;
import com.example.api.model.EstadoReserva;
import com.example.api.model.Habitacion;
import com.example.api.model.Huesped;
import com.example.api.model.Reserva;
import com.example.api.repository.ReservaRepository;
import com.example.api.soap.DivisasCliente;
import com.example.api.soap.PagosCliente;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;

@Service
public class ReservaService {

    private final ReservaRepository reservaRepository;
    private final HabitacionService habitacionService;
    private final HuespedService huespedService;
    private final DivisasCliente divisasCliente;
    private final PagosCliente pagosCliente;

    public ReservaService(ReservaRepository reservaRepository,
                          HabitacionService habitacionService,
                          HuespedService huespedService,
                          DivisasCliente divisasCliente,
                          PagosCliente pagosCliente) {
        this.reservaRepository = reservaRepository;
        this.habitacionService = habitacionService;
        this.huespedService = huespedService;
        this.divisasCliente = divisasCliente;
        this.pagosCliente = pagosCliente;
    }

    @Transactional
    public ReservaRespuesta crear(ReservaPeticion peticion) {
        ValidadorFechas.validarEstancia(peticion.fechaEntrada(), peticion.fechaSalida());

        Huesped huesped = huespedService.buscarPorId(peticion.huesped());
        Habitacion habitacion = habitacionService.buscarParaReservar(peticion.habitacion());

        if (!habitacion.isActiva()) {
            throw new ReglaNegocioException("La habitación " + habitacion.getNumero()
                    + " está inactiva y no se puede reservar");
        }
        if (peticion.numHuespedes() > habitacion.getCapacidad()) {
            throw new ReglaNegocioException("La habitación " + habitacion.getNumero() + " ("
                    + habitacion.getTipo() + ") admite máximo " + habitacion.getCapacidad()
                    + " huésped(es); se pidieron " + peticion.numHuespedes());
        }

        if (reservaRepository.existeTraslape(habitacion, peticion.fechaEntrada(), peticion.fechaSalida())) {
            throw new ConflictoException("La habitación " + habitacion.getNumero()
                    + " ya está reservada en esas fechas");
        }

        BigDecimal total = calcularTotal(habitacion.getPrecioNoche(),
                peticion.fechaEntrada(), peticion.fechaSalida());

        Reserva nueva = new Reserva(habitacion, huesped, peticion.fechaEntrada(),
                peticion.fechaSalida(), peticion.numHuespedes(), total);
        return ReservaRespuesta.desde(reservaRepository.save(nueva));
    }

    @Transactional(readOnly = true)
    public ReservaRespuesta obtener(Long id) {
        return ReservaRespuesta.desde(buscarPorId(id));
    }

    @Transactional(readOnly = true)
    public List<ReservaRespuesta> listar(EstadoReserva estado, Long huespedId) {
        return reservaRepository.buscarConFiltros(estado, huespedId).stream()
                .map(ReservaRespuesta::desde)
                .toList();
    }

    @Transactional
    public ReservaRespuesta pagar(Long id, PagoPeticion peticion) {
        Reserva reserva = buscarPorId(id);
        if (reserva.getEstado() != EstadoReserva.PENDIENTE) {
            throw new ConflictoException("Solo se pueden pagar reservas en estado PENDIENTE (estado actual: "
                    + reserva.getEstado() + ")");
        }

        String monedaDestino = peticion.moneda().trim().toUpperCase(Locale.ROOT);
        BigDecimal montoACobrar = "MXN".equals(monedaDestino)
                ? reserva.getTotal()
                : divisasCliente.convertir(reserva.getTotal(), "MXN", monedaDestino);

        String referencia = ReservaRespuesta.PREFIJO_FOLIO + reserva.getId();
        String folioPago = pagosCliente.autorizarPago(
                referencia, montoACobrar, monedaDestino, peticion.tokenTarjeta());

        reserva.confirmarPago(folioPago, monedaDestino, montoACobrar);
        return ReservaRespuesta.desde(reserva);
    }

    @Transactional
    public FacturaRespuesta facturar(Long id, FacturaPeticion peticion) {
        Reserva reserva = buscarPorId(id);
        if (reserva.getFolioPago() == null || reserva.getEstado() == EstadoReserva.PENDIENTE
                || reserva.getEstado() == EstadoReserva.CANCELADA) {
            throw new ConflictoException("La reserva no tiene un pago válido para facturar");
        }
        if (reserva.getFolioFactura() != null) {
            throw new ConflictoException("La reserva ya cuenta con la factura " + reserva.getFolioFactura());
        }

        String folioFactura = pagosCliente.emitirFactura(
                reserva.getFolioPago(), peticion.rfc(), peticion.razonSocial());

        reserva.registrarFactura(folioFactura);
        return FacturaRespuesta.desde(reserva, peticion.rfc(), peticion.razonSocial());
    }

    @Transactional
    public ReservaRespuesta cancelar(Long id) {
        Reserva reserva = buscarPorId(id);
        if (reserva.getEstado() != EstadoReserva.PENDIENTE && reserva.getEstado() != EstadoReserva.CONFIRMADA) {
            throw new ConflictoException("No se puede cancelar una reserva en estado " + reserva.getEstado());
        }

        if (reserva.getEstado() == EstadoReserva.CONFIRMADA && reserva.getFolioPago() != null) {
            pagosCliente.reembolsarPago(reserva.getFolioPago());
        }

        reserva.cancelar();
        return ReservaRespuesta.desde(reserva);
    }

    @Transactional
    public ReservaRespuesta registrarLlegada(Long id) {
        Reserva reserva = buscarPorId(id);
        reserva.registrarLlegada();
        return ReservaRespuesta.desde(reserva);
    }

    @Transactional
    public ReservaRespuesta registrarSalida(Long id) {
        Reserva reserva = buscarPorId(id);
        reserva.registrarSalida();
        return ReservaRespuesta.desde(reserva);
    }

    public Reserva buscarPorId(Long id) {
        return reservaRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe la reserva " + id));
    }

    private BigDecimal calcularTotal(BigDecimal precioNoche, LocalDate entrada, LocalDate salida) {
        long noches = ChronoUnit.DAYS.between(entrada, salida);
        return precioNoche.multiply(BigDecimal.valueOf(noches)).setScale(2, RoundingMode.HALF_UP);
    }
}