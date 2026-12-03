// ============================================================================
// ServicioSoapException.java · Excepción HTTP 502 para fallos SOAP inesperados
// Qué es: Error de integración que se lanza cuando un servicio SOAP responde
//         con un Fault no esperado o un error técnico de protocolo.
// De qué depende: ApiException (clase base) y org.springframework.http.HttpStatus.
// ============================================================================
package com.example.api.exception;

import org.springframework.http.HttpStatus;

// 502 Bad Gateway: el servicio SOAP externo devolvió un fallo inesperado.
public class ServicioSoapException extends ApiException {

    public ServicioSoapException(String mensaje) {
        // Se usa BAD_GATEWAY (502) porque nuestra API actúa como fachada frente
        // a los sistemas heredados y reporta que la respuesta externa falló.
        super(HttpStatus.BAD_GATEWAY, mensaje);
    }
}