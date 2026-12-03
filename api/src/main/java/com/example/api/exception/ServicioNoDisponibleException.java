// ============================================================================
// ServicioNoDisponibleException.java · Excepción HTTP 503 para SOAP apagado
// Qué es: Error de integración que se lanza cuando no se puede conectar con
//         un servicio SOAP (servicio detenido o tiempo de espera agotado).
// De qué depende: ApiException (clase base) y org.springframework.http.HttpStatus.
// ============================================================================
package com.example.api.exception;

import org.springframework.http.HttpStatus;

// 503 Service Unavailable: el servicio SOAP externo está apagado o no responde.
public class ServicioNoDisponibleException extends ApiException {

    public ServicioNoDisponibleException(String mensaje) {
        // Se usa SERVICE_UNAVAILABLE (503) para cumplir la regla de autonomía
        // y responder con ProblemDetail sin exponer errores de red internos.
        super(HttpStatus.SERVICE_UNAVAILABLE, mensaje);
    }
}