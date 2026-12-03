// ============================================================================
// PagoRechazadoException.java · Excepción HTTP 402 para pago rechazado
// Qué es: Error de negocio cuando la pasarela SOAP rechaza el cobro
//         (Fault Client.PagoRechazado por fondos insuficientes o tarjeta declinada).
// De qué depende: ApiException y org.springframework.http.HttpStatus.
// ============================================================================
package com.example.api.exception;

import org.springframework.http.HttpStatus;

// 402 Payment Required: la pasarela de pagos rechazó la tarjeta.
public class PagoRechazadoException extends ApiException {

    public PagoRechazadoException(String mensaje) {
        super(HttpStatus.PAYMENT_REQUIRED, mensaje);
    }
}