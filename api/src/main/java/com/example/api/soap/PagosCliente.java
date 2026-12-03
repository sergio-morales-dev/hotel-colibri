// ============================================================================
// PagosCliente.java · Cliente SOAP para pagos, reembolsos y facturación
// Qué es: Componente de Spring que invoca las 4 operaciones del servicio SOAP
//         de pagos y traduce los Faults y fallos de red a excepciones HTTP.
// De qué depende: Bean Pagos (PagosConfig), clases generadas por wsimport
//                 y excepciones HTTP (ApiException y subclases).
// ============================================================================
package com.example.api.soap;

import com.example.api.exception.ConflictoException;
import com.example.api.exception.DatosInvalidosException;
import com.example.api.exception.MonedaNoSoportadaException;
import com.example.api.exception.PagoRechazadoException;
import com.example.api.exception.RecursoNoEncontradoException;
import com.example.api.exception.ServicioNoDisponibleException;
import com.example.api.exception.ServicioSoapException;
import jakarta.xml.ws.WebServiceException;
import jakarta.xml.ws.soap.SOAPFaultException;
import mx.hotelcolibri.pagos.Pagos;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.util.Locale;
import java.util.function.Supplier;

@Component
public class PagosCliente {

    private static final Logger log = LoggerFactory.getLogger(PagosCliente.class);

    private final Pagos port;

    public PagosCliente(Pagos port) {
        this.port = port;
    }

    // Autoriza el cobro de una reserva (ej. referencia "RES-1") y devuelve el folio "PAG-000001".
    public String autorizarPago(String referencia, BigDecimal monto, String moneda, String tokenTarjeta) {
        String monedaNormalizada = moneda.trim().toUpperCase(Locale.ROOT);
        String tokenNormalizado = tokenTarjeta.trim();

        return ejecutarConManejoErrores(
                () -> port.autorizarPago(referencia, monto, monedaNormalizada, tokenNormalizado)
        );
    }

    // Consulta el estado actual de un pago ("APROBADO" o "REEMBOLSADO").
    public String consultarPago(String folioPago) {
        return ejecutarConManejoErrores(() -> port.consultarPago(folioPago.trim()));
    }

    // Reembolsa un pago aprobado y devuelve true si se procesó correctamente.
    public boolean reembolsarPago(String folioPago) {
        Boolean reembolsado = ejecutarConManejoErrores(() -> port.reembolsarPago(folioPago.trim()));
        return Boolean.TRUE.equals(reembolsado);
    }

    // Emite una factura electrónica asociada a un pago aprobado y devuelve "FAC-000001".
    public String emitirFactura(String folioPago, String rfc, String razonSocial) {
        String rfcNormalizado = rfc.trim().toUpperCase(Locale.ROOT);
        String razonNormalizada = razonSocial.trim();

        return ejecutarConManejoErrores(
                () -> port.emitirFactura(folioPago.trim(), rfcNormalizado, razonNormalizada)
        );
    }

    // Traduce todos los Faults de pagos_service.py y los errores de conexión a códigos HTTP.
    private <T> T ejecutarConManejoErrores(Supplier<T> operacion) {
        try {
            return operacion.get();
        } catch (SOAPFaultException e) {
            String codigo = e.getFault() != null && e.getFault().getFaultCodeAsQName() != null
                    ? e.getFault().getFaultCodeAsQName().getLocalPart()
                    : "";
            String detalle = e.getFault() != null
                    ? e.getFault().getFaultString()
                    : "Error en el servicio de pagos";

            throw mapearFault(codigo, detalle, e);
        } catch (WebServiceException e) {
            log.error("Error de comunicación con el servicio de pagos", e);

            if (esFalloDeConexion(e)) {
                throw new ServicioNoDisponibleException(
                        "El servicio de pagos no está disponible. Intente más tarde."
                );
            }

            throw new ServicioSoapException("Error de comunicación con el servicio de pagos.");
        }
    }

    private RuntimeException mapearFault(String codigo, String detalle, SOAPFaultException original) {
        return switch (codigo) {
            case "Client.MontoInvalido", "Client.TokenInvalido", "Client.RfcInvalido" ->
                    new DatosInvalidosException(detalle);
            case "Client.MonedaNoSoportada" ->
                    new MonedaNoSoportadaException(detalle);
            case "Client.PagoRechazado" ->
                    new PagoRechazadoException(detalle);
            case "Client.PagoInexistente" ->
                    new RecursoNoEncontradoException(detalle);
            case "Client.PagoDuplicado", "Client.PagoYaReembolsado",
                 "Client.PagoNoFacturable", "Client.FacturaDuplicada" ->
                    new ConflictoException(detalle);
            default -> {
                log.error("Fault inesperado en servicio de pagos [{}]: {}", codigo, detalle, original);
                yield new ServicioSoapException("Error inesperado al consultar el servicio de pagos.");
            }
        };
    }

    private boolean esFalloDeConexion(Throwable error) {
        Throwable actual = error;
        while (actual != null) {
            if (actual instanceof ConnectException || actual instanceof SocketTimeoutException) {
                return true;
            }
            actual = actual.getCause();
        }
        return false;
    }
}