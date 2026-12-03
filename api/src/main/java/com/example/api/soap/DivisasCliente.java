// ============================================================================
// DivisasCliente.java · Cliente SOAP para el servicio de divisas
// Qué es: Componente de Spring que invoca las operaciones del servicio SOAP
//         de divisas y traduce los Faults y fallos de red a excepciones HTTP.
// De qué depende: Bean Divisas (DivisasConfig), clases generadas por wsimport
//                 y excepciones HTTP (MonedaNoSoportada, ServicioSoap, ServicioNoDisponible).
// ============================================================================
package com.example.api.soap;

import com.example.api.exception.MonedaNoSoportadaException;
import com.example.api.exception.ServicioNoDisponibleException;
import com.example.api.exception.ServicioSoapException;
import jakarta.xml.ws.WebServiceException;
import jakarta.xml.ws.soap.SOAPFaultException;
import mx.hotelcolibri.divisas.Divisas;
import mx.hotelcolibri.divisas.StringArray;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

@Component
public class DivisasCliente {

    private static final Logger log = LoggerFactory.getLogger(DivisasCliente.class);

    private final Divisas port;

    // Inyección por constructor del port configurado una sola vez en DivisasConfig.
    public DivisasCliente(Divisas port) {
        this.port = port;
    }

    // Consulta el catálogo de monedas soportadas por el servicio heredado.
    public List<String> listarMonedas() {
        return ejecutarConManejoErrores(() -> {
            StringArray respuesta = port.listarMonedas();
            if (respuesta == null || respuesta.getString() == null) {
                return Collections.emptyList();
            }
            return respuesta.getString();
        });
    }

    // Convierte un importe de moneda origen a destino delegando la regla al SOAP.
    public BigDecimal convertir(BigDecimal monto, String origen, String destino) {
        String origenNormalizado = origen.trim().toUpperCase(Locale.ROOT);
        String destinoNormalizado = destino.trim().toUpperCase(Locale.ROOT);

        return ejecutarConManejoErrores(
                () -> port.convertir(monto, origenNormalizado, destinoNormalizado)
        );
    }

    // Centraliza la traducción de errores SOAP y de red para no repetir try/catch
    // en cada operación y evitar que lleguen trazas internas al cliente REST.
    private <T> T ejecutarConManejoErrores(Supplier<T> operacion) {
        try {
            return operacion.get();
        } catch (SOAPFaultException e) {
            // SOAPFaultException hereda de WebServiceException, por eso va primero.
            String codigo = e.getFault() != null && e.getFault().getFaultCodeAsQName() != null
                    ? e.getFault().getFaultCodeAsQName().getLocalPart()
                    : "";
            String detalle = e.getFault() != null
                    ? e.getFault().getFaultString()
                    : "Error en el servicio de divisas";

            if ("Client.MonedaNoSoportada".equals(codigo)) {
                throw new MonedaNoSoportadaException(detalle);
            }

            log.error("Fault inesperado en servicio de divisas [{}]: {}", codigo, detalle, e);
            throw new ServicioSoapException("Error inesperado al consultar el servicio de divisas.");
        } catch (WebServiceException e) {
            log.error("Error de comunicación con el servicio de divisas", e);

            if (esFalloDeConexion(e)) {
                throw new ServicioNoDisponibleException(
                        "El servicio de divisas no está disponible. Intente más tarde."
                );
            }

            throw new ServicioSoapException("Error de comunicación con el servicio de divisas.");
        }
    }

    // Recorre la cadena de causas para detectar si el servicio Python está
    // apagado (ConnectException) o tardó demasiado (SocketTimeoutException).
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