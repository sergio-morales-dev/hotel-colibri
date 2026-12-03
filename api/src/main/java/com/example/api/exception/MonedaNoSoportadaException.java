// ============================================================================
// MonedaNoSoportadaException.java · Excepción HTTP 400 para moneda inválida
// Qué es: Error de negocio que se lanza cuando el servicio SOAP de divisas
//         rechaza una moneda con el Fault Client.MonedaNoSoportada.
// De qué depende: ApiException (clase base) y org.springframework.http.HttpStatus.
// ============================================================================
package com.example.api.exception;

import org.springframework.http.HttpStatus;

// 400 Bad Request: el cliente solicitó una moneda que el hotel no soporta (ej. JPY).
public class MonedaNoSoportadaException extends ApiException {

    public MonedaNoSoportadaException(String mensaje) {
        // Se pasa BAD_REQUEST (400) a ApiException para que ManejadorErrores
        // construya el ProblemDetail automáticamente sin duplicar código.
        super(HttpStatus.BAD_REQUEST, mensaje);
    }
}